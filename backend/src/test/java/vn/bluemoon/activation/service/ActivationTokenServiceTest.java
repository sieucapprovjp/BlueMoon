package vn.bluemoon.activation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.bluemoon.activation.entity.ActivationToken;
import vn.bluemoon.activation.repository.ActivationTokenRepository;

@ExtendWith(MockitoExtension.class)
class ActivationTokenServiceTest {

  @Mock private ActivationTokenRepository activationTokenRepository;

  private ActivationTokenService activationTokenService;

  @BeforeEach
  void setUp() {
    activationTokenService = new ActivationTokenService(activationTokenRepository);
  }

  @Test
  void createTokenStoresSha256HashWith24HourExpiry() {
    UUID accountId = UUID.randomUUID();
    when(activationTokenRepository.findUnresolvedByAccountId(accountId)).thenReturn(Optional.empty());
    when(activationTokenRepository.saveAndFlush(any(ActivationToken.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    String rawToken = activationTokenService.createToken(accountId, null);

    assertThat(rawToken).isNotBlank();
    ArgumentCaptor<ActivationToken> captor = ArgumentCaptor.forClass(ActivationToken.class);
    verify(activationTokenRepository).saveAndFlush(captor.capture());

    ActivationToken saved = captor.getValue();
    assertThat(saved.getAccountId()).isEqualTo(accountId);
    assertThat(saved.getTokenHash()).isEqualTo(ActivationTokenService.hashToken(rawToken));
    assertThat(saved.getTokenHash()).hasSize(32);
    assertThat(Duration.between(saved.getIssuedAt(), saved.getExpiresAt())).isEqualTo(Duration.ofHours(24));
    assertThat(saved.getReplacementOfId()).isNull();
    assertThat(saved.getUsedAt()).isNull();
    assertThat(saved.getInvalidatedAt()).isNull();
  }

  @Test
  void createReplacementTokenInvalidatesPriorTokenAndLinksReplacement() {
    UUID accountId = UUID.randomUUID();
    UUID oldTokenId = UUID.randomUUID();

    ActivationToken existing = new ActivationToken();
    existing.setId(oldTokenId);
    existing.setAccountId(accountId);
    existing.setIssuedAt(Instant.now().minus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MICROS));
    existing.setExpiresAt(existing.getIssuedAt().plus(24, ChronoUnit.HOURS));

    when(activationTokenRepository.findUnresolvedByAccountId(accountId)).thenReturn(Optional.of(existing));
    when(activationTokenRepository.saveAndFlush(any(ActivationToken.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    String replacementRawToken = activationTokenService.createReplacementToken(accountId, null);

    assertThat(replacementRawToken).isNotBlank();
    ArgumentCaptor<ActivationToken> captor = ArgumentCaptor.forClass(ActivationToken.class);
    verify(activationTokenRepository, times(2)).saveAndFlush(captor.capture());

    ActivationToken invalidatedOld = captor.getAllValues().get(0);
    ActivationToken createdNew = captor.getAllValues().get(1);

    assertThat(invalidatedOld.getId()).isEqualTo(oldTokenId);
    assertThat(invalidatedOld.getInvalidatedAt()).isNotNull();

    assertThat(createdNew.getReplacementOfId()).isEqualTo(oldTokenId);
    assertThat(createdNew.getTokenHash()).isEqualTo(ActivationTokenService.hashToken(replacementRawToken));
    assertThat(Duration.between(createdNew.getIssuedAt(), createdNew.getExpiresAt()))
        .isEqualTo(Duration.ofHours(24));
  }

  @Test
  void isValidTokenChecksHashUnresolvedAndExpiry() {
    UUID accountId = UUID.randomUUID();
    String rawToken = "sample-raw-token";
    byte[] hash = ActivationTokenService.hashToken(rawToken);

    ActivationToken valid = new ActivationToken();
    valid.setAccountId(accountId);
    valid.setTokenHash(hash);
    valid.setIssuedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
    valid.setExpiresAt(valid.getIssuedAt().plus(24, ChronoUnit.HOURS));

    when(activationTokenRepository.findByTokenHashAndAccountId(hash, accountId)).thenReturn(Optional.of(valid));
    assertThat(activationTokenService.isValidToken(rawToken, accountId)).isTrue();

    valid.setInvalidatedAt(Instant.now());
    assertThat(activationTokenService.isValidToken(rawToken, accountId)).isFalse();

    valid.setInvalidatedAt(null);
    valid.setUsedAt(Instant.now());
    assertThat(activationTokenService.isValidToken(rawToken, accountId)).isFalse();

    valid.setUsedAt(null);
    valid.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
    assertThat(activationTokenService.isValidToken(rawToken, accountId)).isFalse();
  }

  @Test
  void loggingEmailAdapterBuildsFrontendActivationUrlWithoutTrailingSlash() {
    LoggingActivationEmailAdapter adapter = new LoggingActivationEmailAdapter("http://localhost:5173/");
    String url = adapter.buildActivationUrl("abc+123=");
    assertThat(url).isEqualTo("http://localhost:5173/activate?token=abc%2B123%3D");
    adapter.sendActivationEmail(UUID.randomUUID(), "admin@bluemoon.vn", "abc+123=");
  }
}
