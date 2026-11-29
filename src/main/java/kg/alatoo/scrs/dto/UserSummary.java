package kg.alatoo.scrs.dto;

import kg.alatoo.scrs.entity.User;

/** Minimal user info embedded in complaint responses. */
public record UserSummary(Long id, String fullName) {

    public static UserSummary from(User u) {
        return u == null ? null : new UserSummary(u.getId(), u.getFullName());
    }
}
