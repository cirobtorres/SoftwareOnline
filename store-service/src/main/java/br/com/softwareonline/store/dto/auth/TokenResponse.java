package br.com.softwareonline.store.dto.auth;

/**
 * Answer of /login, /refresh and /change-password. Only the web BFF sees it (it stores the
 * tokens in httpOnly cookies). Times in seconds from now.
 */
public record TokenResponse(
        String accessToken,
        String refreshToken,
        long accessTokenExpiresIn,
        long refreshTokenExpiresIn
) {
    @Override
    public String toString() {
        return "TokenResponse[***]";
    }
}
