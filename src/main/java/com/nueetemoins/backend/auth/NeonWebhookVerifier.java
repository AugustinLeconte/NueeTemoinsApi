package com.nueetemoins.backend.auth;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class NeonWebhookVerifier {
    // Préfixe DER (SubjectPublicKeyInfo) d'une clé publique Ed25519 de 32 octets
    private static final byte[] ED25519_PREFIX = HexFormat.of().parseHex("302a300506032b6570032100");
    private static final long MAX_AGE_MS = 5 * 60 * 1000;

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final Map<String, PublicKey> keys = new ConcurrentHashMap<>();

    @Value("${neon.auth.url}")
    private String authUrl;

    public void verify(String rawBody, String signature, String kid, String timestamp) throws Exception {
        if (signature == null || kid == null || timestamp == null) {
            throw new IllegalArgumentException("Missing Neon webhook headers");
        }
        String[] parts = signature.split("\\.", -1); // JWS détachée : header..signature
        if (parts.length != 3 || !parts[1].isEmpty()) {
            throw new IllegalArgumentException("Expected detached JWS");
        }

        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        String payloadB64 = b64.encodeToString(rawBody.getBytes(UTF_8));
        String signedPayloadB64 = b64.encodeToString((timestamp + "." + payloadB64).getBytes(UTF_8));
        byte[] signingInput = (parts[0] + "." + signedPayloadB64).getBytes(UTF_8);

        Signature sig = Signature.getInstance("Ed25519");
        sig.initVerify(publicKey(kid));
        sig.update(signingInput);
        if (!sig.verify(Base64.getUrlDecoder().decode(parts[2]))) {
            throw new SecurityException("Invalid webhook signature");
        }
        if (Math.abs(System.currentTimeMillis() - Long.parseLong(timestamp)) > MAX_AGE_MS) {
            throw new SecurityException("Webhook timestamp too old");
        }
    }

    private PublicKey publicKey(String kid) throws Exception {
        PublicKey cached = keys.get(kid);
        if (cached != null) return cached;

        var req = HttpRequest.newBuilder(URI.create(authUrl + "/.well-known/jwks.json")).build();
        JsonNode jwks = mapper.readTree(http.send(req, BodyHandlers.ofString()).body());
        for (JsonNode jwk : jwks.path("keys")) {
            byte[] x = Base64.getUrlDecoder().decode(jwk.path("x").asString());
            byte[] der = new byte[ED25519_PREFIX.length + x.length];
            System.arraycopy(ED25519_PREFIX, 0, der, 0, ED25519_PREFIX.length);
            System.arraycopy(x, 0, der, ED25519_PREFIX.length, x.length);
            keys.put(jwk.path("kid").asString(),
                KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(der)));
        }
        PublicKey key = keys.get(kid);
        if (key == null) throw new SecurityException("Unknown key id " + kid);
        return key;
    }
}