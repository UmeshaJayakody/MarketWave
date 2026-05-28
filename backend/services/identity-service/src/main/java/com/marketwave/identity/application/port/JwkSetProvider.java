package com.marketwave.identity.application.port;

import java.util.Map;

/** The public keys (JWK Set, RFC 7517) other services use to verify access tokens. */
public interface JwkSetProvider {

    Map<String, Object> publicJwkSet();
}
