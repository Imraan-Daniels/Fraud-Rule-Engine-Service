package za.co.capitecbank.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import za.co.capitecbank.entity.Category;
import za.co.capitecbank.entity.Customer;
import za.co.capitecbank.entity.UserProfile;
import za.co.capitecbank.repository.TransactionRepository;
import za.co.capitecbank.repository.UserProfileRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserProfileService")
class UserProfileServiceTest {

    @Mock private UserProfileRepository profileRepository;
    @Mock private TransactionRepository transactionRepository;

    @InjectMocks
    private UserProfileService service;

    private Customer customer;
    private Category category;
    private UserProfile profile;

    @BeforeEach
    void setUp() {
        customer = Customer.builder()
                .customerId(1L)
                .fullName("Test User")
                .email("test@test.co.za")
                .build();

        category = Category.builder()
                .categoryId(1)
                .categoryCode("B")
                .categoryName("Gambling")
                .build();

        profile = UserProfile.builder()
                .profileId(1L)
                .customer(customer)
                .category(category)
                .avgTransactionAmount(new BigDecimal("100.00"))
                .avgDailyTransactions(new BigDecimal("3.00"))
                .usualHourStart(1)
                .usualHourEnd(3)
                .totalTransactions(9L)
                .lastUpdated(Instant.now())
                .build();
    }

    // -------------------------------------------------------------------------
    // Amount deviation
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("Amount deviation rule")
    class AmountDeviation {

        @Test
        @DisplayName("fires when amount exceeds 3x average and customer has 3+ active days")
        void fires_when_amount_exceeds_3x_average() {
            when(transactionRepository.countDistinctTransactionDaysByCustomerAndCategory(
                    anyLong(), anyInt())).thenReturn(3L);

            int points = service.evaluateProfileDeviation(profile, new BigDecimal("350.00"));

            assertThat(points).isEqualTo(30);
        }

        @Test
        @DisplayName("does not fire when amount equals 3x average")
        void does_not_fire_at_exactly_3x() {
            when(transactionRepository.countDistinctTransactionDaysByCustomerAndCategory(
                    anyLong(), anyInt())).thenReturn(3L);

            int points = service.evaluateProfileDeviation(profile, new BigDecimal("300.00"));

            assertThat(points).isEqualTo(0);
        }

        @Test
        @DisplayName("does not fire when customer has fewer than 3 active days")
        void does_not_fire_with_insufficient_history() {
            when(transactionRepository.countDistinctTransactionDaysByCustomerAndCategory(
                    anyLong(), anyInt())).thenReturn(2L);

            int points = service.evaluateProfileDeviation(profile, new BigDecimal("500.00"));

            assertThat(points).isEqualTo(0);
        }

        @Test
        @DisplayName("does not fire when average is zero — no history yet")
        void does_not_fire_when_average_is_zero() {
            when(transactionRepository.countDistinctTransactionDaysByCustomerAndCategory(
                    anyLong(), anyInt())).thenReturn(3L);

            profile.setAvgTransactionAmount(BigDecimal.ZERO);
            int points = service.evaluateProfileDeviation(profile, new BigDecimal("500.00"));

            assertThat(points).isEqualTo(0);
        }
    }

    // -------------------------------------------------------------------------
    // Frequency deviation
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("Frequency deviation rule")
    class FrequencyDeviation {

        @Test
        @DisplayName("fires when today count exceeds 3x average daily")
        void fires_when_count_exceeds_3x_average() {
            when(transactionRepository.countDistinctTransactionDaysByCustomerAndCategory(
                    anyLong(), anyInt())).thenReturn(3L);

            // avg daily = 3, threshold = 9, today count = 10
            int points = service.evaluateFrequencyDeviation(profile, 10L);

            assertThat(points).isEqualTo(30);
        }

        @Test
        @DisplayName("does not fire when today count equals 3x average")
        void does_not_fire_at_exactly_3x() {
            when(transactionRepository.countDistinctTransactionDaysByCustomerAndCategory(
                    anyLong(), anyInt())).thenReturn(3L);

            int points = service.evaluateFrequencyDeviation(profile, 9L);

            assertThat(points).isEqualTo(0);
        }

        @Test
        @DisplayName("does not fire with insufficient history")
        void does_not_fire_with_insufficient_history() {
            when(transactionRepository.countDistinctTransactionDaysByCustomerAndCategory(
                    anyLong(), anyInt())).thenReturn(1L);

            int points = service.evaluateFrequencyDeviation(profile, 50L);

            assertThat(points).isEqualTo(0);
        }
    }

    // -------------------------------------------------------------------------
    // Whitelist checks
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("Behavioural whitelist")
    class Whitelist {

        @BeforeEach
        void stubActiveDays() {
            when(transactionRepository.countDistinctTransactionDaysByCustomerAndCategory(
                    anyLong(), anyInt())).thenReturn(3L);
        }

        @Test
        @DisplayName("amount within normal when amount <= 2x average")
        void amount_within_normal() {
            // avg = 100, ceiling = 200, amount = 180
            assertThat(service.isAmountWithinNormal(profile, new BigDecimal("180.00"))).isTrue();
        }

        @Test
        @DisplayName("amount not within normal when amount > 2x average")
        void amount_not_within_normal() {
            // avg = 100, ceiling = 200, amount = 250
            assertThat(service.isAmountWithinNormal(profile, new BigDecimal("250.00"))).isFalse();
        }

        @Test
        @DisplayName("amount at exactly 2x average is within normal")
        void amount_at_2x_is_normal() {
            assertThat(service.isAmountWithinNormal(profile, new BigDecimal("200.00"))).isTrue();
        }

        @Test
        @DisplayName("frequency within normal when count <= 1.5x average")
        void frequency_within_normal() {
            // avg daily = 3, ceiling = 4.5, count = 4
            assertThat(service.isFrequencyWithinNormal(profile, 4L)).isTrue();
        }

        @Test
        @DisplayName("frequency not within normal when count > 1.5x average")
        void frequency_not_within_normal() {
            // avg daily = 3, ceiling = 4.5, count = 5
            assertThat(service.isFrequencyWithinNormal(profile, 5L)).isFalse();
        }

        @Test
        @DisplayName("time within normal when hour is inside usual range")
        void time_within_normal_range() {
            // usual 01:00–03:00, hour = 2
            assertThat(service.isTimeWithinNormal(profile, 2)).isTrue();
        }

        @Test
        @DisplayName("time not within normal when hour is outside usual range")
        void time_outside_normal_range() {
            // usual 01:00–03:00, hour = 10
            assertThat(service.isTimeWithinNormal(profile, 10)).isFalse();
        }

        @Test
        @DisplayName("whitelist inactive when customer has fewer than 3 active days")
        void whitelist_inactive_with_insufficient_history() {
            when(transactionRepository.countDistinctTransactionDaysByCustomerAndCategory(
                    anyLong(), anyInt())).thenReturn(2L);

            assertThat(service.isAmountWithinNormal(profile, new BigDecimal("50.00"))).isFalse();
            assertThat(service.isFrequencyWithinNormal(profile, 1L)).isFalse();
            assertThat(service.isTimeWithinNormal(profile, 2)).isFalse();
        }
    }

    // -------------------------------------------------------------------------
    // getOrCreateProfile
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("getOrCreateProfile")
    class GetOrCreateProfile {

        @Test
        @DisplayName("returns existing profile when found")
        void returns_existing_profile() {
            when(profileRepository.findByCustomer_CustomerIdAndCategory_CategoryId(1L, 1))
                    .thenReturn(Optional.of(profile));

            UserProfile result = service.getOrCreateProfile(customer, category);

            assertThat(result).isEqualTo(profile);
        }

        @Test
        @DisplayName("creates new profile when none exists")
        void creates_new_profile_when_missing() {
            when(profileRepository.findByCustomer_CustomerIdAndCategory_CategoryId(1L, 1))
                    .thenReturn(Optional.empty());
            when(profileRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(i -> i.getArgument(0));

            UserProfile result = service.getOrCreateProfile(customer, category);

            assertThat(result.getAvgTransactionAmount()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(result.getTotalTransactions()).isEqualTo(0L);
            assertThat(result.getCustomer()).isEqualTo(customer);
            assertThat(result.getCategory()).isEqualTo(category);
        }
    }
}
