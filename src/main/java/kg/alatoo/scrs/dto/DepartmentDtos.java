package kg.alatoo.scrs.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kg.alatoo.scrs.entity.Department;
import kg.alatoo.scrs.entity.DepartmentType;

public final class DepartmentDtos {

    private DepartmentDtos() {
    }

    public record DepartmentRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 500) String description,
            @NotNull DepartmentType type,
            @Email String email,
            Boolean active) {
    }

    public record DepartmentResponse(Long id, String name, String description, DepartmentType type,
                                     String email, boolean active) {

        public static DepartmentResponse from(Department d) {
            return d == null ? null
                    : new DepartmentResponse(d.getId(), d.getName(), d.getDescription(), d.getType(), d.getEmail(), d.isActive());
        }
    }
}
