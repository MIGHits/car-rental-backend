package com.example.common.util;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.security.Principal;

@Getter
@AllArgsConstructor
public class UserPrincipal implements Principal {
    private final String id;
    private final String email;

    @Override
    public String getName() {
        return id;
    }
}
