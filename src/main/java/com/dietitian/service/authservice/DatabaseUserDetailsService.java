package com.dietitian.service.authservice;

import com.dietitian.models.employeemodels.Employee;
import com.dietitian.models.employeemodels.EmployeeRole;
import com.dietitian.repository.employeerepository.EmployeeRepository;
import com.dietitian.service.employeeservice.EmployeeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final EmployeeRepository employeeRepository;
    private final EmployeeService employeeService;

    public DatabaseUserDetailsService(
            EmployeeRepository employeeRepository,
            EmployeeService employeeService
    ) {
        this.employeeRepository = employeeRepository;
        this.employeeService = employeeService;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Employee employee = employeeRepository.findByUsername(username.trim().toLowerCase())
                .orElseThrow(() -> new UsernameNotFoundException("Employee not found with username: " + username));

        if (!employee.isActive()) {
            throw new DisabledException("Account is deactivated. Please contact admin.");
        }

        List<GrantedAuthority> authorities = new ArrayList<>();
        if (employee.getRole() == EmployeeRole.SUPER_ADMIN) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
            authorities.add(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
        } else {
            authorities.add(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
            List<String> perms = employeeService.deserializePermissions(employee.getPermissions());
            for (String p : perms) {
                authorities.add(new SimpleGrantedAuthority("PERM_" + p));
            }
        }

        return User.builder()
                .username(employee.getUsername())
                .password(employee.getPasswordHash())
                .authorities(authorities)
                .disabled(!employee.isActive())
                .build();
    }
}
