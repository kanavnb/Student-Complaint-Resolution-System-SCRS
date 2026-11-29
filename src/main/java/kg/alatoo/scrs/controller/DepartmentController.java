package kg.alatoo.scrs.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import kg.alatoo.scrs.dto.DepartmentDtos.DepartmentResponse;
import kg.alatoo.scrs.dto.UserResponse;
import kg.alatoo.scrs.service.DepartmentService;
import kg.alatoo.scrs.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Directory")
@RestController
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;
    private final UserService userService;

    @GetMapping("/api/departments")
    public List<DepartmentResponse> departments() {
        return departmentService.findActive();
    }

    /** People a complaint can be assigned to. */
    @GetMapping("/api/users/staff")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<UserResponse> staff() {
        return userService.findStaff();
    }
}
