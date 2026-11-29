package kg.alatoo.scrs.repository;

import kg.alatoo.scrs.entity.Department;
import kg.alatoo.scrs.entity.DepartmentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    boolean existsByNameIgnoreCase(String name);

    List<Department> findByActiveTrueOrderByName();

    Optional<Department> findFirstByTypeAndActiveTrueOrderById(DepartmentType type);
}
