package com.dietitian.controller.notificationcontroller;

import com.dietitian.models.employeemodels.Employee;
import com.dietitian.models.notificationmodels.Notification;
import com.dietitian.models.notificationmodels.NotificationType;
import com.dietitian.service.employeeservice.EmployeeService;
import com.dietitian.service.notificationservice.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final EmployeeService employeeService;

    public NotificationController(
            NotificationService notificationService,
            EmployeeService employeeService
    ) {
        this.notificationService = notificationService;
        this.employeeService = employeeService;
    }

    @GetMapping
    public ResponseEntity<List<Notification>> getNotifications(Authentication authentication) {
        List<Notification> all = notificationService.getNotifications();
        if (isSuperAdmin(authentication)) {
            return ResponseEntity.ok(all);
        }

        Employee employee = getAuthenticatedEmployee(authentication);
        if (employee == null) {
            return ResponseEntity.ok(List.of());
        }

        Set<UUID> assignedIds = new HashSet<>(employeeService.getAssignedBookingIds(employee.getId()));
        List<Notification> filtered = all.stream()
                .filter(n -> n.getType() != NotificationType.PAYMENT_RECEIVED && n.getBookingId() != null && assignedIds.contains(n.getBookingId()))
                .toList();

        return ResponseEntity.ok(filtered);
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Long> getUnreadCount(Authentication authentication) {
        if (isSuperAdmin(authentication)) {
            return ResponseEntity.ok(notificationService.getUnreadCount());
        }

        Employee employee = getAuthenticatedEmployee(authentication);
        if (employee == null) {
            return ResponseEntity.ok(0L);
        }

        Set<UUID> assignedIds = new HashSet<>(employeeService.getAssignedBookingIds(employee.getId()));
        long count = notificationService.getNotifications().stream()
                .filter(n -> Boolean.FALSE.equals(n.getIsRead()) && n.getType() != NotificationType.PAYMENT_RECEIVED && n.getBookingId() != null && assignedIds.contains(n.getBookingId()))
                .count();

        return ResponseEntity.ok(count);
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<Void> markAsRead(
            @PathVariable UUID id
    ) {
        notificationService.markAsRead(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllAsRead() {
        notificationService.markAllAsRead();
        return ResponseEntity.noContent().build();
    }

    private boolean isSuperAdmin(Authentication authentication) {
        if (authentication == null) return false;
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
    }

    private Employee getAuthenticatedEmployee(Authentication authentication) {
        if (authentication == null) return null;
        return employeeService.findByUsername(authentication.getName()).orElse(null);
    }
}