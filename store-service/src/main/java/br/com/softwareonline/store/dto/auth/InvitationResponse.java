package br.com.softwareonline.store.dto.auth;

import java.time.Instant;
import java.util.UUID;

public record InvitationResponse(UUID userId, String email, Instant expiresAt) {}
