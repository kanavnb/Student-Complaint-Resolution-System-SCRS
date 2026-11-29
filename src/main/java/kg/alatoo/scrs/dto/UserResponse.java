package kg.alatoo.scrs.dto;

import kg.alatoo.scrs.entity.User;
import kg.alatoo.scrs.entity.UserRole;

public record UserResponse(Long id, String email, String firstName, String lastName, String studentId, UserRole role) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(), u.getStudentId(), u.getRole());
    }
}
