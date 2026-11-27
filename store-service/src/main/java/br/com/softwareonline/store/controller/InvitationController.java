package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.config.OpenApiConfiguration;
import br.com.softwareonline.store.dto.auth.InvitationResponse;
import br.com.softwareonline.store.dto.auth.InviteRequest;
import br.com.softwareonline.store.service.auth.InvitationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/invitations")
@Tag(name = "Admin: convites", description = "Convite de novos administradores (exige role SUPER_ADMIN)")
@SecurityRequirement(name = OpenApiConfiguration.BEARER)
public class InvitationController {
    private final InvitationService service;

    public InvitationController(InvitationService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Convida um admin (role ADMIN) por e-mail: link válido por 48 h, uso único. Só o super usuário")
    @ApiResponse(responseCode = "409", description = "EMAIL_TAKEN")
    public InvitationResponse invite(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody InviteRequest request) {
        return service.invite(request.email(), UUID.fromString(jwt.getSubject()));
    }
}
