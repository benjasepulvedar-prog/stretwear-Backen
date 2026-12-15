package cl.duoc.streetwear_backend.repositories;

import java.util.Optional;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import cl.duoc.streetwear_backend.models.RefreshToken;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, String> {

    long deleteByExpiresAtBefore(Instant instant);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select token from RefreshToken token where token.tokenId = :tokenId")
    Optional<RefreshToken> findByTokenIdForUpdate(@Param("tokenId") String tokenId);
}
