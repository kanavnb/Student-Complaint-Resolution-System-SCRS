package kg.alatoo.scrs.service;

import kg.alatoo.scrs.dto.UserResponse;
import kg.alatoo.scrs.entity.User;
import kg.alatoo.scrs.entity.UserRole;
import kg.alatoo.scrs.exception.ApiException;
import kg.alatoo.scrs.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    public List<UserResponse> findStaff() {
        return userRepository.findByRoleInOrderByLastName(EnumSet.of(UserRole.STAFF, UserRole.ADMIN))
                .stream().map(UserResponse::from).toList();
    }

    public List<UserResponse> findAll() {
        return userRepository.findAll(Sort.by("id")).stream().map(UserResponse::from).toList();
    }

    @Transactional
    public UserResponse changeRole(Long userId, UserRole role, User admin) {
        if (admin.getId().equals(userId)) {
            throw ApiException.badRequest("You cannot change your own role");
        }
        User user = userRepository.findById(userId).orElseThrow(() -> ApiException.notFound("User", userId));
        user.setRole(role);
        return UserResponse.from(user);
    }
}
