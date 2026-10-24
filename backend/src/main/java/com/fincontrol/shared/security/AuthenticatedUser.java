package com.fincontrol.shared.security;

import java.util.UUID;

/** Principal autenticado extraido do JWT. Use com {@code @AuthenticationPrincipal}. */
public record AuthenticatedUser(UUID id, String email, String name, boolean admin) {}
