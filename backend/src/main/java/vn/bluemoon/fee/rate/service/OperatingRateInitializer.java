package vn.bluemoon.fee.rate.service;

import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import vn.bluemoon.fee.rate.FeeCode;
import vn.bluemoon.fee.rate.dto.FeeRateRequest;
import vn.bluemoon.fee.rate.repository.FeeRateRepository;

/**
 * Enters the approved operating rates (ADR-014) on a first deployment. Opt-in through
 * {@code APP_FEE_DEFAULT_RATES_ENABLED}, like the administrator bootstrap, and never touches a fee code that
 * already has any rate, so rates edited later through the application are not overwritten.
 */
@Component
public class OperatingRateInitializer {
  private static final Logger LOG = LoggerFactory.getLogger(OperatingRateInitializer.class);

  private final FeeRateService service;
  private final FeeRateRepository repository;
  private final boolean enabled;
  private final long serviceRate;
  private final long managementRate;
  private final LocalDate effectiveFrom;

  public OperatingRateInitializer(FeeRateService service, FeeRateRepository repository,
      @Value("${app.fee.default-rates.enabled:false}") boolean enabled,
      @Value("${app.fee.default-rates.service-rate:5000}") long serviceRate,
      @Value("${app.fee.default-rates.management-rate:7000}") long managementRate,
      @Value("${app.fee.default-rates.effective-from:2027-01-01}") LocalDate effectiveFrom) {
    this.service = service;
    this.repository = repository;
    this.enabled = enabled;
    this.serviceRate = serviceRate;
    this.managementRate = managementRate;
    this.effectiveFrom = effectiveFrom;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void onApplicationReady() {
    if (enabled) {
      initialize();
    }
  }

  /** Visible for tests. Returns how many rates were created. */
  public int initialize() {
    int created = 0;
    created += enter(FeeCode.SERVICE_FEE, serviceRate);
    created += enter(FeeCode.MANAGEMENT_FEE, managementRate);
    return created;
  }

  private int enter(FeeCode code, long rate) {
    if (repository.count(code, null) > 0) {
      LOG.info("Default rate for {} skipped: rates already exist.", code);
      return 0;
    }
    FeeRateRequest request = new FeeRateRequest();
    request.setFeeCode(code.name());
    request.setRateVndPerSquareMeter(rate);
    request.setEffectiveFrom(effectiveFrom);
    service.create(request);
    LOG.info("Default rate entered: {} = {} VND/m2/month from {}.", code, rate, effectiveFrom);
    return 1;
  }
}
