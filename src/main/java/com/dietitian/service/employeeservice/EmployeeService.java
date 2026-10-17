package com.dietitian.service.employeeservice;

import com.dietitian.dto.*;
import com.dietitian.models.employeemodels.Employee;
import com.dietitian.models.employeemodels.EmployeeClientAccess;
import com.dietitian.models.employeemodels.EmployeeRole;
import com.dietitian.repository.employeerepository.EmployeeClientAccessRepository;
import com.dietitian.repository.employeerepository.EmployeeRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final EmployeeClientAccessRepository clientAccessRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    public EmployeeService(
            EmployeeRepository employeeRepository,
            EmployeeClientAccessRepository clientAccessRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.employeeRepository = employeeRepository;
        this.clientAccessRepository = clientAccessRepository;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = new ObjectMapper();
    }

    @Value("${app.admin-username}")
    private String adminUsername;

    @Value("${app.admin-password}")
    private String adminPassword;

    /**
     * Seeds the Super Admin (Ruchika) account on startup if it doesn't already exist.
     */
    @PostConstruct
    @Transactional
    public void initSuperAdmin() {
        if (adminUsername == null || adminUsername.isBlank()) {
            return;
        }

        Optional<Employee> existing = employeeRepository.findByUsername(adminUsername.trim());
        if (existing.isEmpty()) {
            log.info("Seeding default Super Admin employee: {}", adminUsername);
            Employee superAdmin = new Employee();
            superAdmin.setUsername(adminUsername.trim());
            superAdmin.setPasswordHash(passwordEncoder.encode(adminPassword.trim()));
            superAdmin.setDisplayName("Ruchika");
            superAdmin.setRole(EmployeeRole.SUPER_ADMIN);
            superAdmin.setActive(true);
            superAdmin.setPermissions("[\"ALL\"]");
            employeeRepository.save(superAdmin);
        } else {
            Employee superAdmin = existing.get();
            if (superAdmin.getRole() != EmployeeRole.SUPER_ADMIN) {
                superAdmin.setRole(EmployeeRole.SUPER_ADMIN);
                superAdmin.setActive(true);
                employeeRepository.save(superAdmin);
            }
        }
    }

    @Transactional
    public EmployeeResponse createEmployee(CreateEmployeeRequest request) {
        String username = request.username().trim().toLowerCase();
        if (employeeRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username '" + username + "' is already taken.");
        }

        Employee employee = new Employee();
        employee.setUsername(username);
        employee.setPasswordHash(passwordEncoder.encode(request.password().trim()));
        employee.setDisplayName(request.displayName().trim());
        employee.setEmail(request.email() != null ? request.email().trim() : null);
        employee.setPhone(request.phone() != null ? request.phone().trim() : null);
        employee.setRole(EmployeeRole.EMPLOYEE);
        employee.setActive(true);
        employee.setPermissions(serializePermissions(request.permissions()));

        Employee saved = employeeRepository.save(employee);
        log.info("Created new employee: id={}, username={}", saved.getId(), saved.getUsername());
        return toResponse(saved, 0);
    }

    @Transactional
    public EmployeeResponse updateEmployee(UUID id, UpdateEmployeeRequest request) {
        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found with id: " + id));

        employee.setDisplayName(request.displayName().trim());
        employee.setEmail(request.email() != null ? request.email().trim() : null);
        employee.setPhone(request.phone() != null ? request.phone().trim() : null);

        // Do not allow deactivating super admin
        if (employee.getRole() != EmployeeRole.SUPER_ADMIN) {
            if (request.active() != null) {
                employee.setActive(request.active());
            }
            if (request.permissions() != null) {
                employee.setPermissions(serializePermissions(request.permissions()));
            }
        }

        Employee saved = employeeRepository.save(employee);
        long clientCount = clientAccessRepository.countByEmployeeId(id);
        return toResponse(saved, clientCount);
    }

    @Transactional
    public void resetPassword(UUID id, String newPassword) {
        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found with id: " + id));

        employee.setPasswordHash(passwordEncoder.encode(newPassword.trim()));
        employeeRepository.save(employee);
        log.info("Password reset successfully for employee: {}", employee.getUsername());
    }

    @Transactional
    public void deleteEmployee(UUID id) {
        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found with id: " + id));

        if (employee.getRole() == EmployeeRole.SUPER_ADMIN) {
            throw new IllegalArgumentException("Cannot delete the Super Admin account.");
        }

        clientAccessRepository.deleteByEmployeeId(id);
        employeeRepository.delete(employee);
        log.info("Deleted employee: id={}, username={}", id, employee.getUsername());
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> getAllEmployees() {
        List<Employee> employees = employeeRepository.findAllByOrderByCreatedAtDesc();
        List<EmployeeResponse> responses = new ArrayList<>();
        for (Employee emp : employees) {
            long clientCount = clientAccessRepository.countByEmployeeId(emp.getId());
            responses.add(toResponse(emp, clientCount));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getEmployeeById(UUID id) {
        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found with id: " + id));
        long clientCount = clientAccessRepository.countByEmployeeId(id);
        return toResponse(employee, clientCount);
    }

    @Transactional(readOnly = true)
    public Optional<Employee> findByUsername(String username) {
        return employeeRepository.findByUsername(username);
    }

    // --- Client Assignment Methods ---

    @Transactional(readOnly = true)
    public List<UUID> getAssignedBookingIds(UUID employeeId) {
        return clientAccessRepository.findBookingIdsByEmployeeId(employeeId);
    }

    @Transactional
    public void assignClients(UUID employeeId, List<UUID> bookingIds) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new IllegalArgumentException("Employee not found with id: " + employeeId);
        }

        for (UUID bookingId : bookingIds) {
            if (!clientAccessRepository.existsByEmployeeIdAndBookingId(employeeId, bookingId)) {
                EmployeeClientAccess access = new EmployeeClientAccess();
                access.setEmployeeId(employeeId);
                access.setBookingId(bookingId);
                clientAccessRepository.save(access);
            }
        }
        log.info("Assigned {} clients to employee id={}", bookingIds.size(), employeeId);
    }

    @Transactional
    public void unassignClient(UUID employeeId, UUID bookingId) {
        clientAccessRepository.deleteByEmployeeIdAndBookingId(employeeId, bookingId);
        log.info("Removed client bookingId={} from employee id={}", bookingId, employeeId);
    }

    @Transactional(readOnly = true)
    public boolean hasClientAccess(UUID employeeId, UUID bookingId) {
        Employee emp = employeeRepository.findById(employeeId).orElse(null);
        if (emp == null || !emp.isActive()) {
            return false;
        }
        if (emp.getRole() == EmployeeRole.SUPER_ADMIN) {
            return true;
        }
        return clientAccessRepository.existsByEmployeeIdAndBookingId(employeeId, bookingId);
    }

    public boolean hasPermission(Employee emp, String permissionKey) {
        if (emp == null || !emp.isActive()) {
            return false;
        }
        if (emp.getRole() == EmployeeRole.SUPER_ADMIN) {
            return true;
        }
        List<String> perms = deserializePermissions(emp.getPermissions());
        return perms.contains("ALL") || perms.contains(permissionKey);
    }

    // --- Helper Methods ---

    public List<String> deserializePermissions(String permissionsJson) {
        if (permissionsJson == null || permissionsJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(permissionsJson, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.warn("Failed to parse permissions JSON: {}", permissionsJson);
            return Collections.emptyList();
        }
    }

    public String serializePermissions(List<String> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(permissions);
        } catch (Exception e) {
            log.error("Failed to serialize permissions", e);
            return "[]";
        }
    }

    private EmployeeResponse toResponse(Employee emp, long clientCount) {
        return new EmployeeResponse(
                emp.getId(),
                emp.getUsername(),
                emp.getDisplayName(),
                emp.getEmail(),
                emp.getPhone(),
                emp.getRole().name(),
                emp.isActive(),
                deserializePermissions(emp.getPermissions()),
                clientCount,
                emp.getCreatedAt()
        );
    }
}
