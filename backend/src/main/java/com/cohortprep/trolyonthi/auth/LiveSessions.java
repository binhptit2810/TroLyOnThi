package com.cohortprep.trolyonthi.auth;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionBindingListener;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class LiveSessions {
    public record Revocation(long user, long version, HttpSession keep) {}
    private record Entry(long user, long version) {}
    private final ConcurrentHashMap<HttpSession, Entry> active = new ConcurrentHashMap<>();

    public void register(HttpSession session, UserPrincipal principal) {
        var entry = new Entry(principal.getId(), principal.getSessionVersion());
        session.setAttribute(LiveSessions.class.getName(), new HttpSessionBindingListener() {
            @Override public void valueBound(HttpSessionBindingEvent event) {
                active.put(event.getSession(), entry);
            }
            @Override public void valueUnbound(HttpSessionBindingEvent event) {
                active.remove(event.getSession(), entry);
            }
        });
    }

    // Only revoke on commit. The database version also protects sessions on other instances.
    @TransactionalEventListener
    public void revoke(Revocation event) {
        active.forEach((session, entry) -> {
            if (entry.user() != event.user() || entry.version() >= event.version()) return;
            try {
                if (event.keep() == null || !session.getId().equals(event.keep().getId())) session.invalidate();
            } catch (IllegalStateException expired) {
                active.remove(session, entry);
            }
        });
    }
}
