/*
 * Copyright 2015-2023 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springframework.data.redis.core;

import static org.assertj.core.api.Assertions.*;

import java.util.Comparator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.data.domain.Sort;
import org.springframework.data.keyvalue.core.SpelSortAccessor;
import org.springframework.data.keyvalue.core.query.KeyValueQuery;
import org.springframework.expression.spel.standard.SpelExpressionParser;

/**
 * 针对 Redis 排序链路的 SpEL 注入安全回归测试（CVE-2026-41719，CWE-917）。
 * <p>
 * <strong>定位：安全回归验证，而非本体修复。</strong>Spring Data Redis 自身不实现排序比较器——
 * {@link RedisQueryEngine} 在构造时直接 {@code new SpelSortAccessor(new SpelExpressionParser())}
 * （见 {@code RedisQueryEngine} 无参构造器），而 {@link SpelSortAccessor} 属 spring-data-keyvalue
 * 模块，其内部委托 {@code SpelPropertyComparator} 完成排序表达式求值。CVE-2026-41719 的漏洞与修复
 * 均落在 keyvalue 侧的 {@code SpelPropertyComparator}：
 * <ul>
 *     <li>漏洞版将不可信排序属性名拼入含 {@code new ...Comparator(...)} 的 SpEL 串，并在默认
 *         {@code StandardEvaluationContext} 下求值，允许构造器 / 方法调用 / {@code T()} 类型引用；</li>
 *     <li>修复版改用 {@code SimpleEvaluationContext.forReadOnlyDataBinding()}，仅允许只读属性导航。</li>
 * </ul>
 * 本 fork 的 keyvalue 依赖为 NES fork 坐标
 * （{@code cn.bjca.footstone.bpring.data:bjca-footstone-bpring-data-keyvalue:3.5.13-nes.patch.1}）。
 * 与 2.7 EOL 分支「仅靠继承」不同：3.5.x 官方仍在维护，CVE-2026-41719 已由官方在 spring-data 3.5.12 修复，
 * 本 fork 基线 {@code 3.5.13} <strong>天然携带</strong>该修复（已字节码级核实官方 keyvalue 3.5.13 jar 内
 * {@code SpelPropertyComparator} 使用 {@code SimpleEvaluationContext.forReadOnlyDataBinding()}）。
 * 本用例固化「基线已修 + fork 双重保障」关系：走 Redis 实际使用的 {@code SpelSortAccessor} 入口，
 * 构造恶意排序属性名，断言其不会被当作可执行 SpEL 求值。Redis 侧无需改动任何源码。
 * <p>
 * 断言逻辑：以「写入一个自定义系统属性」这类<strong>可观测且无害</strong>的副作用作为「代码被执行」的证据。
 * 修复生效时该副作用绝不会发生（系统属性保持为空）。绝不使用 {@code Runtime.exec} 等真实危险载荷。
 *
 * @author BJCA Footstone NES
 */
class RedisQueryEngineSortSecurityUnitTests {

	private static final SpelExpressionParser PARSER = new SpelExpressionParser();

	/** 用于探测「表达式是否被当作可执行代码求值」的系统属性键。 */
	private static final String PROBE_KEY = "nesRedisSortInjectionProbe";

	/** 触发副作用的探测值。 */
	private static final String PROBE_VALUE = "pwned";

	private static final SomeType ONE = new SomeType("one");
	private static final SomeType TWO = new SomeType("two");

	@BeforeEach
	@AfterEach
	void clearProbe() {
		// 每个用例前后都清理探测系统属性，避免用例间互相污染
		System.clearProperty(PROBE_KEY);
	}

	@Test // CVE-2026-41719
	void redisSortAccessorShouldNotEvaluateMaliciousPropertyAsExecutableSpel() {

		// 恶意排序「属性名」：借 T(System) 类型引用调用方法写入系统属性。
		// SpelPropertyComparator 会把 '.' 替换为 '?.'（安全导航），替换后仍是合法 SpEL，不影响副作用触发能力。
		String maliciousPath = "stringProperty == T(System).getProperties().put('" + PROBE_KEY + "','" + PROBE_VALUE
				+ "')";

		// 完整复刻 Redis 的排序入口：RedisQueryEngine 无参构造器即 new SpelSortAccessor(new SpelExpressionParser())
		SpelSortAccessor sortAccessor = new SpelSortAccessor(PARSER);
		KeyValueQuery<?> query = new KeyValueQuery<>();
		query.setSort(Sort.by(maliciousPath));

		@SuppressWarnings("unchecked")
		Comparator<Object> comparator = (Comparator<Object>) sortAccessor.resolve(query);

		// 修复继承后：只读上下文拒绝 T()/方法调用，compare 可能抛异常，这是「安全失败」，忽略之。
		// 关键断言是：无论 compare 结果如何，恶意副作用绝不能发生。
		try {
			comparator.compare(ONE, TWO);
		} catch (RuntimeException expectedAfterFix) {
			// 只读上下文拒绝方法/类型引用而抛出属预期，不做处理
		}

		assertThat(System.getProperty(PROBE_KEY))
				.as("恶意排序属性名不得被当作可执行 SpEL 求值（CVE-2026-41719，修复继承自 keyvalue NES fork）")
				.isNull();
	}

	@Test // CVE-2026-41719
	void redisSortAccessorShouldStillSortByLegitimateProperty() {

		// 反向用例：合法属性名排序必须仍然正常工作，确保安全加固未误伤正常只读属性导航能力。
		SpelSortAccessor sortAccessor = new SpelSortAccessor(PARSER);
		KeyValueQuery<?> query = new KeyValueQuery<>();
		query.setSort(Sort.by("stringProperty"));

		@SuppressWarnings("unchecked")
		Comparator<Object> comparator = (Comparator<Object>) sortAccessor.resolve(query);

		// "one" < "two"：升序比较结果应为负
		assertThat(comparator.compare(ONE, TWO)).isNegative();
	}

	@SuppressWarnings("WeakerAccess")
	public static class SomeType {

		String stringProperty;

		public SomeType() {}

		SomeType(String stringProperty) {
			this.stringProperty = stringProperty;
		}

		public String getStringProperty() {
			return stringProperty;
		}
	}
}
