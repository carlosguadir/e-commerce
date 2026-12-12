package com.blossom.shop.support;

import org.springframework.test.context.DynamicPropertyRegistry;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

public final class TestJwtKeys {

    private static final Path DIRECTORY;

    static {
        try {
            DIRECTORY = Files.createTempDirectory("blossom-jwt");
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            writePem(DIRECTORY.resolve("private.pem"), "PRIVATE KEY", keyPair.getPrivate().getEncoded());
            writePem(DIRECTORY.resolve("public.pem"), "PUBLIC KEY", keyPair.getPublic().getEncoded());
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private TestJwtKeys() {
    }

    public static void register(DynamicPropertyRegistry registry) {
        registry.add("app.security.jwt.private-key-path",
                () -> DIRECTORY.resolve("private.pem").toString());
        registry.add("app.security.jwt.public-key-path",
                () -> DIRECTORY.resolve("public.pem").toString());
        registry.add("app.security.jwt.key-id", () -> "test-kid");
    }

    private static void writePem(Path path, String type, byte[] der) throws IOException {
        String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(der);
        Files.writeString(
                path,
                "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n");
    }
}
