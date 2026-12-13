package vn.bluemoon.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.bluemoon.auth.entity.RefreshSession;
import vn.bluemoon.auth.exception.ReuseDetectedException;
import vn.bluemoon.auth.repository.RefreshSessionRepository;

@ExtendWith(MockitoExtension.class)
class RefreshSessionServiceTest {
  @Mock RefreshSessionRepository repository;

  @Test
  void rotatesRefreshTokenAndExtendsSlidingExpiryByThirtyDays() {
    RefreshSessionService service = new RefreshSessionService(repository, 30);
    UUID accountId = UUID.randomUUID();
    UUID familyId = UUID.randomUUID();
    RefreshSession current = session(accountId, familyId, RefreshSessionService.hashToken("presented"));
    when(repository.findLockedByTokenHash(RefreshSessionService.hashToken("presented"))).thenReturn(Optional.of(current));
    when(repository.saveAndFlush(any(RefreshSession.class))).thenAnswer(call -> {
      RefreshSession saved = call.getArgument(0);
      if (saved.getId() == null) saved.setId(UUID.randomUUID());
      return saved;
    });

    RefreshSessionService.IssuedRefresh issued = service.rotate("presented");

    assertThat(current.getRevocationReason()).isEqualTo(RefreshSessionService.REASON_ROTATED);
    assertThat(issued.rawToken()).isNotEqualTo("presented");
    assertThat(issued.session().getAccountId()).isEqualTo(accountId);
    assertThat(issued.session().getTokenFamilyId()).isEqualTo(familyId);
    assertThat(issued.session().getTokenHash()).containsExactly(RefreshSessionService.hashToken(issued.rawToken()));
    assertThat(Duration.between(issued.session().getLastUsedAt(), issued.session().getExpiresAt())).isEqualTo(Duration.ofDays(30));
    verify(repository, times(2)).saveAndFlush(any(RefreshSession.class));
  }

  @Test
  void reuseOfRotatedTokenRevokesEveryUnrevokedSessionInItsFamily() {
    RefreshSessionService service = new RefreshSessionService(repository, 30);
    UUID familyId = UUID.randomUUID();
    RefreshSession old = session(UUID.randomUUID(), familyId, RefreshSessionService.hashToken("old"));
    old.setRevokedAt(Instant.now());
    old.setRevocationReason(RefreshSessionService.REASON_ROTATED);
    RefreshSession current = session(old.getAccountId(), familyId, RefreshSessionService.hashToken("new"));
    when(repository.findLockedByTokenHash(RefreshSessionService.hashToken("old"))).thenReturn(Optional.of(old));
    when(repository.findByTokenFamilyId(familyId)).thenReturn(List.of(old, current));

    assertThatThrownBy(() -> service.rotate("old")).isInstanceOf(ReuseDetectedException.class);

    assertThat(current.getRevocationReason()).isEqualTo(RefreshSessionService.REASON_REUSE_DETECTED);
    assertThat(current.getRevokedAt()).isNotNull();
    verify(repository).save(current);
  }

  private static RefreshSession session(UUID accountId, UUID familyId, byte[] tokenHash) {
    RefreshSession session = new RefreshSession();
    session.setId(UUID.randomUUID());
    session.setAccountId(accountId);
    session.setTokenFamilyId(familyId);
    session.setTokenHash(tokenHash);
    session.setIssuedAt(Instant.now().minusSeconds(30));
    session.setExpiresAt(Instant.now().plus(Duration.ofDays(30)));
    return session;
  }
}
