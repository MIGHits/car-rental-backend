import com.application.security.JwtProvider;
import com.application.service.implementations.AuthServiceImpl;
import com.example.entities.User;
import com.example.entities.UserEntity;
import com.example.entities.RefreshTokenEntity;
import com.example.repositories.RefreshTokenJpaRepository;
import com.example.common.security.JwtProperties;
import java.time.LocalDateTime;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import com.example.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtProvider jwtProvider;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenJpaRepository refreshTokens;

    @Mock
    private JwtProperties properties;

    @InjectMocks
    private AuthServiceImpl authService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setActive(true);
        user.setEmail("test@example.com");
        user.setPassword("hashed-password");
    }



    @Test
    void shouldThrowIfUserNotFoundOnLogin() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(null);

        assertThrows(RuntimeException.class, () -> authService.login("unknown@example.com", "any-password"));
    }

    @Test
    void shouldThrowIfPasswordDoesNotMatch() {
        when(userRepository.findByEmail("test@example.com")).thenReturn(user);
        when(passwordEncoder.matches("wrong-password", "hashed-password")).thenReturn(false);

        assertThrows(RuntimeException.class, () -> authService.login("test@example.com", "wrong-password"));
    }



    @Test
    void shouldThrowIfRefreshTokenInvalid() {
        when(jwtProvider.validateToken("invalid-token")).thenReturn(false);

        assertThrows(RuntimeException.class, () -> authService.refreshToken("invalid-token"));
    }


    @Test
    void refreshReturnsTheTokenStoredForTheNextRequest() {
        var account = new UserEntity();
        account.setActive(true);
        var stored = new RefreshTokenEntity();
        stored.setUser(account);
        stored.setToken("old");
        stored.setExpiresAt(LocalDateTime.now().plusDays(1));
        when(jwtProvider.validateToken("old")).thenReturn(true);
        when(refreshTokens.findForRotation("old")).thenReturn(Optional.of(stored));
        when(jwtProvider.generateAccessToken(any(User.class))).thenReturn("access");
        when(jwtProvider.generateRefreshToken(any(User.class))).thenReturn("next");
        when(properties.getRefreshTokenExpiration()).thenReturn("7d");

        var pair = authService.refreshToken("old");

        assertEquals("access", pair.getAccessToken());
        assertEquals("next", pair.getRefreshToken());
        assertEquals(pair.getRefreshToken(), stored.getToken());
        verify(refreshTokens).save(stored);
    }
}
