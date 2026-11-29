package kg.alatoo.scrs.service;

import kg.alatoo.scrs.dto.DepartmentDtos.DepartmentRequest;
import kg.alatoo.scrs.dto.DepartmentDtos.DepartmentResponse;
import kg.alatoo.scrs.entity.Department;
import kg.alatoo.scrs.exception.ApiException;
import kg.alatoo.scrs.repository.DepartmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    public List<DepartmentResponse> findActive() {
        return departmentRepository.findByActiveTrueOrderByName().stream().map(DepartmentResponse::from).toList();
    }

    public List<DepartmentResponse> findAll() {
        return departmentRepository.findAll(Sort.by("name")).stream().map(DepartmentResponse::from).toList();
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        if (departmentRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw ApiException.conflict("Department '" + request.name() + "' already exists");
        }
        Department d = new Department(request.name().trim(), request.description(), request.type(), request.email());
        if (request.active() != null) {
            d.setActive(request.active());
        }
        return DepartmentResponse.from(departmentRepository.save(d));
    }

    @Transactional
    public DepartmentResponse update(Long id, DepartmentRequest request) {
        Department d = departmentRepository.findById(id).orElseThrow(() -> ApiException.notFound("Department", id));
        String name = request.name().trim();
        if (!d.getName().equalsIgnoreCase(name) && departmentRepository.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("Department '" + name + "' already exists");
        }
        d.setName(name);
        d.setDescription(request.description());
        d.setType(request.type());
        d.setEmail(request.email());
        if (request.active() != null) {
            d.setActive(request.active());
        }
        return DepartmentResponse.from(d);
    }

    /** Soft delete: old complaints keep pointing at the department. */
    @Transactional
    public void deactivate(Long id) {
        Department d = departmentRepository.findById(id).orElseThrow(() -> ApiException.notFound("Department", id));
        d.setActive(false);
    }
}
