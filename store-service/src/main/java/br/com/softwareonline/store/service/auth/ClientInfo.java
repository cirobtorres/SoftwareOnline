package br.com.softwareonline.store.service.auth;

/** Who is calling: real browser IP (see ClientInfoResolver) and User-Agent. Both may be null. */
public record ClientInfo(String ip, String userAgent) {
    public static final ClientInfo UNKNOWN = new ClientInfo(null, null);
}
