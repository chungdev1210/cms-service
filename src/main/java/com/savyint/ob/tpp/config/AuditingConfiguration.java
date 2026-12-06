package com.savyint.ob.tpp.config;

import com.savyint.ob.tpp.security.CmsPrincipal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.Optional;

@Configuration
public class AuditingConfiguration {
    @Bean
    AuditorAware<String> auditorAware() {
        return () -> {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof CmsPrincipal principal) {
                return Optional.of(principal.username());
            }
            return Optional.of("system");
        };
    }
}
