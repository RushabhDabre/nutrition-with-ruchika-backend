package com.dietitian.repository.employeerepository;

import com.dietitian.models.employeemodels.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, UUID> {
    Optional<Employee> findByUsername(String username);
    boolean existsByUsername(String username);
    List<Employee> findAllByOrderByCreatedAtDesc();
}
