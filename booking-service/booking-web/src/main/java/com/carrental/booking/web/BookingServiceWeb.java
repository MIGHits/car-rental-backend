package com.carrental.booking.web;

import com.example.common.util.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.util.Optional;

@EnableScheduling
@EnableKafka
@EnableJpaAuditing(auditorAwareRef = "auditorProvider")
@SpringBootApplication(
        scanBasePackages = "com.carrental.booking"
)
@EnableJpaRepositories(basePackages = "com.carrental.booking.infrastructure.repository")
@EntityScan(basePackages = "com.carrental.booking.infrastructure.entity")
public class BookingServiceWeb {
    public static void main(String[] args) {

        SpringApplication.run(BookingServiceWeb.class, args);
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public AuditorAware<String> auditorProvider() {
        Logger log = LoggerFactory.getLogger(BookingServiceWeb.class);
        return () -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
                Object principal = auth.getPrincipal();
                if (principal instanceof UserPrincipal userPrincipal) {
                    String userId = userPrincipal.getId();
                    log.debug("AuditorAware: Returning userId={}", userId);
                    return Optional.of(userId);
                }
                log.warn("AuditorAware: Principal is not UserPrincipal, found {}", principal.getClass());
            }
            log.debug("AuditorAware: Returning default 'system'");
            return Optional.of("system");
        };
    }

}
