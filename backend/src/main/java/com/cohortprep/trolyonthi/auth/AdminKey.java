package com.cohortprep.trolyonthi.auth;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.encrypt.Encryptors;
import org.springframework.security.crypto.encrypt.TextEncryptor;
import org.springframework.stereotype.Component;

@Component
final class AdminKey {
    private final TextEncryptor cipher;

    AdminKey(Environment env, @Value("${APP_ADMIN_TOTP_KEY:}") String key,
             @Value("${APP_KEY_DIRECTORY:${user.home}/.cohortprep}") String directory) throws IOException {
        if (key.isBlank()) {
            if (env.matchesProfiles("prod", "production")) {
                throw new IllegalStateException("Missing APP_ADMIN_TOTP_KEY");
            }
            key = env.matchesProfiles("test") ? TokenHashUtils.generateOpaqueToken(32) : devKey(Path.of(directory));
        }
        if (key.length() < 32) throw new IllegalStateException("APP_ADMIN_TOTP_KEY is too short");
        cipher = Encryptors.delux(key, "ea65ca77e32844f4272af0a49a22bc76");
    }

    private static String devKey(Path dir) throws IOException {
        Files.createDirectories(dir);
        Path path = dir.resolve("admin-totp.key");
        if (!Files.exists(path)) {
            if (Files.getFileStore(dir).supportsFileAttributeView("posix")) {
                Files.createFile(path, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            } else {
                Files.createFile(path);
            }
            Files.writeString(path, TokenHashUtils.generateOpaqueToken(32), StandardOpenOption.WRITE);
        }
        return Files.readString(path).strip();
    }

    String seal(long user, String secret) { return cipher.encrypt(user + ":" + secret); }

    String open(long user, String sealed) {
        String value = cipher.decrypt(sealed);
        if (!value.startsWith(user + ":")) throw new IllegalStateException("Invalid TOTP owner");
        return value.substring(value.indexOf(':') + 1);
    }
}
