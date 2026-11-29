package kg.alatoo.scrs.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import kg.alatoo.scrs.dto.DepartmentDtos.DepartmentRequest;
import kg.alatoo.scrs.dto.DepartmentDtos.DepartmentResponse;
import kg.alatoo.scrs.dto.UserResponse;
import kg.alatoo.scrs.entity.User;
import kg.alatoo.scrs.entity.UserRole;
import kg.alatoo.scrs.service.DepartmentService;
import kg.alatoo.scrs.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Everything under /api/admin requires ROLE_ADMIN (see SecurityConfig). */
@Tag(name = "Admin")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;
    private final DepartmentService departmentService;

    public record RoleRequest(@NotNull UserRole role) {
    }

    @GetMapping("/users")
    public List<UserResponse> users() {
        return userService.findAll();
    }

    @PatchMapping("/users/{id}/role")
    public UserResponse changeRole(@PathVariable Long id, @Valid @RequestBody RoleRequest request,
                                   @AuthenticationPrincipal User admin) {
        return userService.changeRole(id, request.role(), admin);
    }

    @GetMapping("/departments")
    public List<DepartmentResponse> departments() {
        return departmentService.findAll();
    }

    @PostMapping("/departments")
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentResponse createDepartment(@Valid @RequestBody DepartmentRequest request) {
        return departmentService.create(request);
    }

    @PutMapping("/departments/{id}")
    public DepartmentResponse updateDepartment(@PathVariable Long id, @Valid @RequestBody DepartmentRequest request) {
        return departmentService.update(id, request);
    }

    @DeleteMapping("/departments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateDepartment(@PathVariable Long id) {
        departmentService.deactivate(id);
    }
}
