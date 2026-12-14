package vn.bluemoon.fee.statistics;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.bluemoon.common.exception.ApiExceptionHandler;
import vn.bluemoon.config.RequestIdFilter;
import vn.bluemoon.config.SecurityConfig;
import vn.bluemoon.fee.common.FeeException;
import vn.bluemoon.fee.common.FeeExceptionHandler;
import vn.bluemoon.fee.rate.FeeCode;
import vn.bluemoon.fee.statistics.controller.FeeStatisticsController;
import vn.bluemoon.fee.statistics.dto.ContributionStatisticsResponse;
import vn.bluemoon.fee.statistics.dto.ContributionStatisticsRow;
import vn.bluemoon.fee.statistics.dto.MandatoryFeeStatisticsResponse;
import vn.bluemoon.fee.statistics.dto.MandatoryFeeStatisticsRow;
import vn.bluemoon.fee.statistics.dto.MandatoryFeeStatisticsTotals;
import vn.bluemoon.fee.statistics.service.FamilyStatisticsService;
import vn.bluemoon.fee.statistics.service.FeeStatisticsService;

@WithMockUser(roles = "STAFF")
@WebMvcTest(controllers = FeeStatisticsController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
    properties = "FRONTEND_ORIGIN=http://localhost:5173")
@Import({SecurityConfig.class, RequestIdFilter.class, ApiExceptionHandler.class, FeeExceptionHandler.class})
class FeeStatisticsWebTest {
  @Autowired MockMvc mvc;
  @MockitoBean FeeStatisticsService service;
  @MockitoBean FamilyStatisticsService families;

  @Test
  void returnsMandatoryStatisticsWithNullRateWhenNothingIsDue() throws Exception {
    LocalDate jan = LocalDate.of(2027, 1, 1);
    when(service.mandatoryFees(eq(jan), eq(jan), eq("SERVICE_FEE"))).thenReturn(
        new MandatoryFeeStatisticsResponse(
            List.of(new MandatoryFeeStatisticsRow(jan, FeeCode.SERVICE_FEE, 0, 0, 0, 0, null)),
            new MandatoryFeeStatisticsTotals(0, 0, 0, null)));

    mvc.perform(get("/api/v1/statistics/mandatory-fees").param("monthFrom", "2027-01-01")
            .param("monthTo", "2027-01-01").param("feeCode", "SERVICE_FEE"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].feeCode").value("SERVICE_FEE"))
        .andExpect(jsonPath("$.items[0].collectionRate").value((Object) null))
        .andExpect(jsonPath("$.totals.collectionRate").value((Object) null));

    when(service.mandatoryFees(eq(null), eq(null), eq(null))).thenReturn(
        new MandatoryFeeStatisticsResponse(List.of(), new MandatoryFeeStatisticsTotals(
            1000, 250, 750, new BigDecimal("0.2500"))));
    mvc.perform(get("/api/v1/statistics/mandatory-fees"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totals.collectionRate").value(0.25));
  }

  @Test
  void mapsValidationAndMalformedRequests() throws Exception {
    doThrow(FeeException.validation("monthFrom", "Not a first of month."))
        .when(service).mandatoryFees(eq(LocalDate.of(2027, 1, 15)), eq(null), eq(null));
    mvc.perform(get("/api/v1/statistics/mandatory-fees").param("monthFrom", "2027-01-15"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

    mvc.perform(get("/api/v1/statistics/mandatory-fees").param("monthFrom", "January"))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/statistics/contributions").param("campaignId", "nope"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void returnsContributionStatistics() throws Exception {
    UUID campaign = UUID.randomUUID();
    when(service.contributions(eq(null), eq(null), eq(null))).thenReturn(
        new ContributionStatisticsResponse(List.of(new ContributionStatisticsRow(campaign,
            "Quỹ khuyến học", "ACTIVE", 5000000L, 3, 600000)), 600000, 3));

    mvc.perform(get("/api/v1/statistics/contributions"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].campaignName").value("Quỹ khuyến học"))
        .andExpect(jsonPath("$.items[0].targetAmount").value(5000000))
        .andExpect(jsonPath("$.totalNetAmount").value(600000))
        .andExpect(jsonPath("$.totalReceiptCount").value(3));
  }
}
