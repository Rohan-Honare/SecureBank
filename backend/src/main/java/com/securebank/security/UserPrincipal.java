package com.securebank.security;

import java.util.Set;

public record UserPrincipal(Long id, String email, Set<String> roles) {}
