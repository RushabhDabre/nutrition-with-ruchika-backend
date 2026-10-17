package com.dietitian.repository.employeerepository;

import com.dietitian.models.employeemodels.EmployeeClientAccess;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EmployeeClientAccessRepository extends JpaRepository<EmployeeClientAccess, UUID> {

    List<EmployeeClientAccess> findByEmployeeId(UUID employeeId);

    List<EmployeeClientAccess> findByBookingId(UUID bookingId);

    boolean existsByEmployeeIdAndBookingId(UUID employeeId, UUID bookingId);

    @Modifying
    void deleteByEmployeeIdAndBookingId(UUID employeeId, UUID bookingId);

    @Modifying
    void deleteByEmployeeId(UUID employeeId);

    @Modifying
    void deleteByBookingId(UUID bookingId);

    @Query("SELECT a.bookingId FROM EmployeeClientAccess a WHERE a.employeeId = :employeeId")
    List<UUID> findBookingIdsByEmployeeId(@Param("employeeId") UUID employeeId);

    @Query("SELECT a.employeeId FROM EmployeeClientAccess a WHERE a.bookingId = :bookingId")
    List<UUID> findEmployeeIdsByBookingId(@Param("bookingId") UUID bookingId);

    long countByEmployeeId(UUID employeeId);
}
