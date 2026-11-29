package kg.alatoo.scrs.repository;

import kg.alatoo.scrs.entity.User;
import kg.alatoo.scrs.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByStudentId(String studentId);

    List<User> findByRoleInOrderByLastName(Collection<UserRole> roles);
}
