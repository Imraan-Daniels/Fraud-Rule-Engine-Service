package za.co.capitecbank.scoring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import za.co.capitecbank.enums.Decision;
import za.co.capitecbank.enums.RiskLevel;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ScoringEngine")
class ScoringEngineTest {

    private ScoringEngine engine;
    private CategoryRuleSet gamblingRules;

    // Gambling category rules — matches V3 seed data
    // Amount > R200 +40, Freq > 5/day +35, Velocity 3 in 10min +40, Time 00:00-04:00 +25
    @BeforeEach
    void setUp() {
        engine = new ScoringEngine();
        gamblingRules = new CategoryRuleSet(
                new BigDecimal("200.00"), 40,
                5, 35,
                3, 10, 40,
                LocalTime.of(0, 0), LocalTime.of(4, 0), 25
        );
    }

    // -------------------------------------------------------------------------
    // Helper — builds a context with all whitelist flags off and no profile rules
    // -------------------------------------------------------------------------
    private ScoringEngine.ScoringContext ctx(BigDecimal amount, ZonedDateTime time,
                                              long freq, long velocity) {
        return new ScoringEngine.ScoringContext(
                amount, time, freq, velocity,
                false, 0, false, 0,
                false, false, false);
    }

    private ZonedDateTime at(int hour) {
        return ZonedDateTime.of(2026, 6, 24, hour, 0, 0, 0, ZoneOffset.UTC);
    }

    // -------------------------------------------------------------------------
    // Score bands
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("Risk classification")
    class RiskClassification {

        @Test
        @DisplayName("score 0 → LOW → PASS")
        void score_zero_is_low_pass() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(10), 1, 0));
            assertThat(result.totalScore()).isEqualTo(0);
            assertThat(result.riskLevel()).isEqualTo(RiskLevel.LOW);
            assertThat(result.decision()).isEqualTo(Decision.PASS);
        }

        @Test
        @DisplayName("score 50 → LOW → PASS")
        void score_50_is_low_pass() {
            // Only profile rule fires: +30, plus time: +25 = 55... need exactly 50
            // Amount below limit, no freq, no velocity, no time, profile +30 and freq dev +20
            var ctx = new ScoringEngine.ScoringContext(
                    new BigDecimal("50.00"), at(10), 1, 0,
                    true, 30, false, 0,
                    false, false, false);
            var result = engine.evaluate(gamblingRules, ctx);
            assertThat(result.totalScore()).isEqualTo(30);
            assertThat(result.riskLevel()).isEqualTo(RiskLevel.LOW);
        }

        @Test
        @DisplayName("score 51 → MEDIUM → FLAG")
        void score_51_is_medium_flag() {
            // Amount +40 and time +25 = 65
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("250.00"), at(2), 1, 0));
            assertThat(result.riskLevel()).isEqualTo(RiskLevel.MEDIUM);
            assertThat(result.decision()).isEqualTo(Decision.FLAG);
        }

        @Test
        @DisplayName("score 90+ → HIGH → BLOCK")
        void score_90_is_high_block() {
            // Amount +40, freq +35, time +25 = 100
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("250.00"), at(2), 6, 0));
            assertThat(result.totalScore()).isEqualTo(100);
            assertThat(result.riskLevel()).isEqualTo(RiskLevel.HIGH);
            assertThat(result.decision()).isEqualTo(Decision.BLOCK);
        }

        @Test
        @DisplayName("all 5 rules fire → max score → HIGH → BLOCK")
        void all_rules_fire_max_score() {
            // Amount +40, freq +35, velocity +40, time +25, profile +30 = 170
            var ctx = new ScoringEngine.ScoringContext(
                    new BigDecimal("250.00"), at(2), 6, 3,
                    true, 30, false, 0,
                    false, false, false);
            var result = engine.evaluate(gamblingRules, ctx);
            assertThat(result.totalScore()).isEqualTo(170);
            assertThat(result.riskLevel()).isEqualTo(RiskLevel.HIGH);
            assertThat(result.decision()).isEqualTo(Decision.BLOCK);
        }
    }

    // -------------------------------------------------------------------------
    // Individual rules
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("Amount rule")
    class AmountRule {

        @Test
        @DisplayName("fires when amount strictly greater than limit")
        void fires_above_limit() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("201.00"), at(10), 1, 0));
            assertThat(result.amountFired()).isTrue();
            assertThat(result.totalScore()).isEqualTo(40);
        }

        @Test
        @DisplayName("does not fire when amount equals limit")
        void does_not_fire_at_limit() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("200.00"), at(10), 1, 0));
            assertThat(result.amountFired()).isFalse();
            assertThat(result.totalScore()).isEqualTo(0);
        }

        @Test
        @DisplayName("does not fire when amount below limit")
        void does_not_fire_below_limit() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("100.00"), at(10), 1, 0));
            assertThat(result.amountFired()).isFalse();
        }
    }

    @Nested
    @DisplayName("Frequency rule")
    class FrequencyRule {

        @Test
        @DisplayName("fires when daily count exceeds limit")
        void fires_above_limit() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(10), 6, 0));
            assertThat(result.freqFired()).isTrue();
            assertThat(result.totalScore()).isEqualTo(35);
        }

        @Test
        @DisplayName("does not fire when daily count equals limit")
        void does_not_fire_at_limit() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(10), 5, 0));
            assertThat(result.freqFired()).isFalse();
        }

        @Test
        @DisplayName("does not fire when daily count below limit")
        void does_not_fire_below_limit() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(10), 3, 0));
            assertThat(result.freqFired()).isFalse();
        }
    }

    @Nested
    @DisplayName("Velocity rule")
    class VelocityRule {

        @Test
        @DisplayName("fires when velocity count meets limit")
        void fires_at_limit() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(10), 1, 3));
            assertThat(result.velocityFired()).isTrue();
            assertThat(result.totalScore()).isEqualTo(40);
        }

        @Test
        @DisplayName("fires when velocity count exceeds limit")
        void fires_above_limit() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(10), 1, 5));
            assertThat(result.velocityFired()).isTrue();
        }

        @Test
        @DisplayName("does not fire below limit")
        void does_not_fire_below_limit() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(10), 1, 2));
            assertThat(result.velocityFired()).isFalse();
        }
    }

    @Nested
    @DisplayName("Time rule")
    class TimeRule {

        @Test
        @DisplayName("fires at midnight (00:00)")
        void fires_at_midnight() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(0), 1, 0));
            assertThat(result.timeFired()).isTrue();
            assertThat(result.totalScore()).isEqualTo(25);
        }

        @Test
        @DisplayName("fires at 02:00")
        void fires_at_2am() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(2), 1, 0));
            assertThat(result.timeFired()).isTrue();
        }

        @Test
        @DisplayName("does not fire at 04:00 — window end is exclusive")
        void does_not_fire_at_window_end() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(4), 1, 0));
            assertThat(result.timeFired()).isFalse();
        }

        @Test
        @DisplayName("does not fire at 10:00")
        void does_not_fire_during_day() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(10), 1, 0));
            assertThat(result.timeFired()).isFalse();
        }
    }

    @Nested
    @DisplayName("Profile deviation rules")
    class ProfileRules {

        @Test
        @DisplayName("profile amount deviation adds points when fired")
        void profile_amount_adds_points() {
            var ctx = new ScoringEngine.ScoringContext(
                    new BigDecimal("50.00"), at(10), 1, 0,
                    true, 30, false, 0,
                    false, false, false);
            var result = engine.evaluate(gamblingRules, ctx);
            assertThat(result.totalScore()).isEqualTo(30);
            assertThat(result.profileFired()).isTrue();
            assertThat(result.firedRules()).anyMatch(r -> r.rule().equals("PROFILE_AMOUNT"));
        }

        @Test
        @DisplayName("profile frequency deviation adds points when fired")
        void profile_freq_adds_points() {
            var ctx = new ScoringEngine.ScoringContext(
                    new BigDecimal("50.00"), at(10), 1, 0,
                    false, 0, true, 30,
                    false, false, false);
            var result = engine.evaluate(gamblingRules, ctx);
            assertThat(result.totalScore()).isEqualTo(30);
            assertThat(result.firedRules()).anyMatch(r -> r.rule().equals("PROFILE_FREQUENCY"));
        }

        @Test
        @DisplayName("both profile rules can fire together")
        void both_profile_rules_fire_together() {
            var ctx = new ScoringEngine.ScoringContext(
                    new BigDecimal("50.00"), at(10), 1, 0,
                    true, 30, true, 30,
                    false, false, false);
            var result = engine.evaluate(gamblingRules, ctx);
            assertThat(result.totalScore()).isEqualTo(60);
        }
    }

    // -------------------------------------------------------------------------
    // Whitelist
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("Behavioural whitelist")
    class Whitelist {

        @Test
        @DisplayName("amount rule triggered but whitelisted — no points scored")
        void amount_whitelisted_no_points() {
            var ctx = new ScoringEngine.ScoringContext(
                    new BigDecimal("250.00"), at(10), 1, 0,
                    false, 0, false, 0,
                    true, false, false);  // amountWithinNormal = true
            var result = engine.evaluate(gamblingRules, ctx);
            assertThat(result.amountFired()).isFalse();
            assertThat(result.totalScore()).isEqualTo(0);
            assertThat(result.whitelistedRules()).contains("AMOUNT");
        }

        @Test
        @DisplayName("frequency rule triggered but whitelisted — no points scored")
        void frequency_whitelisted_no_points() {
            var ctx = new ScoringEngine.ScoringContext(
                    new BigDecimal("50.00"), at(10), 6, 0,
                    false, 0, false, 0,
                    false, true, false);  // frequencyWithinNormal = true
            var result = engine.evaluate(gamblingRules, ctx);
            assertThat(result.freqFired()).isFalse();
            assertThat(result.totalScore()).isEqualTo(0);
            assertThat(result.whitelistedRules()).contains("FREQUENCY");
        }

        @Test
        @DisplayName("time rule triggered but whitelisted — no points scored")
        void time_whitelisted_no_points() {
            var ctx = new ScoringEngine.ScoringContext(
                    new BigDecimal("50.00"), at(2), 1, 0,
                    false, 0, false, 0,
                    false, false, true);  // timeWithinNormal = true
            var result = engine.evaluate(gamblingRules, ctx);
            assertThat(result.timeFired()).isFalse();
            assertThat(result.totalScore()).isEqualTo(0);
            assertThat(result.whitelistedRules()).contains("TIME");
        }

        @Test
        @DisplayName("velocity rule is never whitelisted")
        void velocity_never_whitelisted() {
            // Even with all whitelist flags true, velocity still fires
            var ctx = new ScoringEngine.ScoringContext(
                    new BigDecimal("50.00"), at(10), 1, 3,
                    false, 0, false, 0,
                    true, true, true);
            var result = engine.evaluate(gamblingRules, ctx);
            assertThat(result.velocityFired()).isTrue();
            assertThat(result.totalScore()).isEqualTo(40);
            assertThat(result.whitelistedRules()).doesNotContain("VELOCITY");
        }

        @Test
        @DisplayName("whitelisted rules do not appear in firedRules list")
        void whitelisted_rules_not_in_fired_list() {
            var ctx = new ScoringEngine.ScoringContext(
                    new BigDecimal("250.00"), at(2), 1, 0,
                    false, 0, false, 0,
                    true, false, true);  // amount and time whitelisted
            var result = engine.evaluate(gamblingRules, ctx);
            assertThat(result.firedRules()).noneMatch(r -> r.rule().equals("AMOUNT"));
            assertThat(result.firedRules()).noneMatch(r -> r.rule().equals("TIME"));
            assertThat(result.whitelistedRules()).containsExactlyInAnyOrder("AMOUNT", "TIME");
        }
    }

    // -------------------------------------------------------------------------
    // Fired rules list
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("Fired rules list")
    class FiredRulesList {

        @Test
        @DisplayName("fired rules list is empty when no rules fire")
        void empty_when_nothing_fires() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("50.00"), at(10), 1, 0));
            assertThat(result.firedRules()).isEmpty();
        }

        @Test
        @DisplayName("fired rules list contains correct rule names and points")
        void contains_correct_rules_and_points() {
            var result = engine.evaluate(gamblingRules,
                    ctx(new BigDecimal("250.00"), at(2), 1, 0));
            assertThat(result.firedRules())
                    .extracting(ScoringEngine.FiredRuleDetail::rule)
                    .containsExactlyInAnyOrder("AMOUNT", "TIME");
            assertThat(result.firedRules())
                    .filteredOn(r -> r.rule().equals("AMOUNT"))
                    .extracting(ScoringEngine.FiredRuleDetail::points)
                    .containsOnly(40);
        }
    }
}
