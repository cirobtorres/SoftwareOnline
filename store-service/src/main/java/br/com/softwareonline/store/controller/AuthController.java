package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.config.OpenApiConfiguration;
import br.com.softwareonline.store.dto.auth.ChangePasswordRequest;
import br.com.softwareonline.store.dto.auth.EmailRequest;
import br.com.softwareonline.store.dto.auth.LoginRequest;
import br.com.softwareonline.store.dto.auth.MeResponse;
import br.com.softwareonline.store.dto.auth.OneTimeTokenRequest;
import br.com.softwareonline.store.dto.auth.RefreshTokenRequest;
import br.com.softwareonline.store.dto.auth.SetPasswordRequest;
import br.com.softwareonline.store.dto.auth.TokenResponse;
import br.com.softwareonline.store.service.auth.AuthService;
import br.com.softwareonline.store.service.auth.ClientInfoResolver;
import br.com.softwareonline.store.service.auth.MinimumDuration;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Admin authentication (SPEC §6.5). Called only by the web BFF, never by the browser.
 * Public routes: StoreSecurityConfiguration.PUBLIC_AUTH_PATHS. The others need the Bearer token.
 */
@RestController
@RequestMapping("/api/admin/auth")
@Tag(name = "Admin: autenticação", description = "Login, sessão e senha dos administradores")
public class AuthController {
    private final AuthService service;
    private final ClientInfoResolver clients;
    private final AuthProperties properties;

    public AuthController(AuthService service, ClientInfoResolver clients, AuthProperties properties) {
        this.service = service;
        this.clients = clients;
        this.properties = properties;
    }

    @PostMapping("/login")
    @Operation(summary = "Entra com e-mail e senha. Qualquer falha responde 401 INVALID_CREDENTIALS")
    @ApiResponse(responseCode = "401", description = "INVALID_CREDENTIALS (mensagem genérica)")
    @ApiResponse(responseCode = "429", description = "RATE_LIMITED")
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return service.login(request.email(), request.password(), clients.resolve(http));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Troca o refresh token por um par novo (rotação com janela de tolerância de 15 s)")
    @ApiResponse(responseCode = "401", description = "REFRESH_TOKEN_INVALID ou REFRESH_REUSE_DETECTED")
    public TokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request, HttpServletRequest http) {
        return service.refresh(request.refreshToken(), clients.resolve(http));
    }

    @PostMapping("/logout")
    @Operation(summary = "Sai deste dispositivo (revoga a família do refresh token). Sempre 204")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        service.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-all")
    @SecurityRequirement(name = OpenApiConfiguration.BEARER)
    @Operation(summary = "Sai de todos os dispositivos (refresh tokens e access tokens emitidos até agora)")
    public ResponseEntity<Void> logoutAll(@AuthenticationPrincipal Jwt jwt) {
        service.logoutAll(userId(jwt));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @SecurityRequirement(name = OpenApiConfiguration.BEARER)
    @Operation(summary = "Dados do usuário logado")
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return service.me(userId(jwt));
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Valida o e-mail pelo token do link")
    @ApiResponse(responseCode = "400", description = "INVALID_TOKEN")
    public ResponseEntity<Void> verifyEmail(@Valid @RequestBody OneTimeTokenRequest request) {
        service.verifyEmail(request.token());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Reenvia a verificação. Sempre 204 e tempo parecido, exista o e-mail ou não")
    @ApiResponse(responseCode = "429", description = "RATE_LIMITED")
    public ResponseEntity<Void> resendVerification(@Valid @RequestBody EmailRequest request, HttpServletRequest http) {
        MinimumDuration.run(properties.recoveryMinResponseTime(),
                () -> service.resendVerification(request.email(), clients.resolve(http)));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Envia o link de redefinição. Sempre 204 e tempo parecido, exista o e-mail ou não")
    @ApiResponse(responseCode = "429", description = "RATE_LIMITED")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody EmailRequest request, HttpServletRequest http) {
        MinimumDuration.run(properties.recoveryMinResponseTime(),
                () -> service.forgotPassword(request.email(), clients.resolve(http)));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Define a nova senha pelo token do link (revoga todas as sessões)")
    @ApiResponse(responseCode = "400", description = "INVALID_TOKEN ou VALIDATION_FAILED (política de senha)")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody SetPasswordRequest request) {
        service.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/accept-invite")
    @Operation(summary = "Aceita o convite: define a senha e marca o e-mail como verificado")
    @ApiResponse(responseCode = "400", description = "INVALID_TOKEN ou VALIDATION_FAILED (política de senha)")
    public ResponseEntity<Void> acceptInvite(@Valid @RequestBody SetPasswordRequest request) {
        service.acceptInvite(request.token(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    @SecurityRequirement(name = OpenApiConfiguration.BEARER)
    @Operation(summary = "Troca a senha (exige a atual). Derruba as outras sessões e devolve um par novo para esta")
    @ApiResponse(responseCode = "400", description = "INVALID_CURRENT_PASSWORD ou VALIDATION_FAILED")
    public TokenResponse changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest http
    ) {
        return service.changePassword(userId(jwt), request.currentPassword(), request.newPassword(), clients.resolve(http));
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
