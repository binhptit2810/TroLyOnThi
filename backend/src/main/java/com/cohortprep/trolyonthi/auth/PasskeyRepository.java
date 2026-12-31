package com.cohortprep.trolyonthi.auth;

import com.yubico.webauthn.CredentialRepository;
import com.yubico.webauthn.RegisteredCredential;
import com.yubico.webauthn.data.ByteArray;
import com.yubico.webauthn.data.PublicKeyCredentialDescriptor;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class PasskeyRepository implements CredentialRepository {
    private final JdbcTemplate db;

    PasskeyRepository(JdbcTemplate db) { this.db = db; }

    // WebAuthn uses the profile email for display and an opaque, stable user handle.
    @Override
    public Set<PublicKeyCredentialDescriptor> getCredentialIdsForUsername(String username) {
        return Set.copyOf(db.query("SELECT credential_id FROM admin_passkeys k JOIN users u ON u.id=k.user_id WHERE u.email=?",
                (rs, i) -> PublicKeyCredentialDescriptor.builder().id(new ByteArray(rs.getBytes(1))).build(),
                username));
    }

    @Override
    public Optional<ByteArray> getUserHandleForUsername(String username) {
        return db.query("SELECT user_handle FROM admin_passkeys k JOIN users u ON u.id=k.user_id WHERE u.email=? LIMIT 1",
                (rs, i) -> new ByteArray(rs.getBytes(1)), username).stream().findFirst();
    }

    @Override
    public Optional<String> getUsernameForUserHandle(ByteArray handle) {
        return db.query("SELECT u.email FROM admin_passkeys k JOIN users u ON u.id=k.user_id WHERE user_handle=? LIMIT 1",
                (rs, i) -> rs.getString(1), handle.getBytes()).stream().findFirst();
    }

    @Override
    public Optional<RegisteredCredential> lookup(ByteArray id, ByteArray handle) {
        return lookupAll(id).stream().filter(key -> key.getUserHandle().equals(handle)).findFirst();
    }

    @Override
    public Set<RegisteredCredential> lookupAll(ByteArray id) {
        return Set.copyOf(db.query("""
                SELECT user_handle,public_key_cose,signature_count FROM admin_passkeys WHERE credential_id=?
                """, (rs, i) -> RegisteredCredential.builder().credentialId(id)
                .userHandle(new ByteArray(rs.getBytes(1))).publicKeyCose(new ByteArray(rs.getBytes(2)))
                .signatureCount(rs.getLong(3)).build(), id.getBytes()));
    }
}
