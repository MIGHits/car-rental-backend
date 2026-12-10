package com.carrental.security;

import com.example.common.util.UserPrincipal;
import com.carrental.service.interfaces.CarService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
public class CarSecurity {

    private final CarService svc;

    public CarSecurity(CarService svc) {
        this.svc = svc;
    }

    public boolean isOwner(UUID carId) {

        String owner = svc.getById(carId).getCreatedBy();

        String current = Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .map(Authentication::getPrincipal)
                .filter(UserPrincipal.class::isInstance)
                .map(UserPrincipal.class::cast)
                .map(UserPrincipal::getEmail)
                .orElse("null");

        log.debug("isOwner check  ► carId={}  owner={}  current={}", carId, owner, current);

        return owner.equals(current);
    }
}
