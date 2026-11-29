package kg.alatoo.scrs.config;

import kg.alatoo.scrs.entity.Department;
import kg.alatoo.scrs.entity.DepartmentType;
import kg.alatoo.scrs.entity.User;
import kg.alatoo.scrs.entity.UserRole;
import kg.alatoo.scrs.repository.DepartmentRepository;
import kg.alatoo.scrs.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the default departments on an empty database and, when app.seed.demo-users is on,
 * one account per role so the system can be tried right after `docker compose up`.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {

    private final DepartmentRepository departments;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.demo-users:false}")
    private boolean seedDemoUsers;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (departments.count() == 0) {
            departments.save(new Department("Academic Affairs", "Courses, grades, exams and teachers",
                    DepartmentType.ACADEMIC, "academic@alatoo.edu.kg"));
            departments.save(new Department("Facilities", "Classrooms, dormitories, cafeteria, repairs",
                    DepartmentType.FACILITY, "facilities@alatoo.edu.kg"));
            departments.save(new Department("Student Office", "Documents, scholarships, administration",
                    DepartmentType.ADMINISTRATION, "office@alatoo.edu.kg"));
            departments.save(new Department("IT Support", "Wi-Fi, accounts, LMS and computer labs",
                    DepartmentType.IT, "it@alatoo.edu.kg"));
            log.info("Seeded default departments");
        }
        if (seedDemoUsers) {
            createIfMissing("admin@alatoo.edu.kg", "Admin", "User", null, UserRole.ADMIN);
            createIfMissing("staff@alatoo.edu.kg", "Staff", "Member", null, UserRole.STAFF);
            createIfMissing("student@alatoo.edu.kg", "Demo", "Student", "S-0001", UserRole.STUDENT);
        }
    }

    private void createIfMissing(String email, String first, String last, String studentId, UserRole role) {
        if (!users.existsByEmailIgnoreCase(email)) {
            users.save(new User(email, passwordEncoder.encode("password123"), first, last, studentId, role));
            log.info("Seeded demo {} account {}", role, email);
        }
    }
}
