package com.softwarecompany.serviceportal.services;

import com.softwarecompany.serviceportal.models.Role;
import com.softwarecompany.serviceportal.models.ServiceRequest;
import com.softwarecompany.serviceportal.repositories.DepartmentRepository;
import com.softwarecompany.serviceportal.repositories.ServiceRequestRepository;
import com.softwarecompany.serviceportal.repositories.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AdminService {

    @Autowired
    UserRepository userRepository;

    @Autowired
    ServiceRequestRepository requestRepository;

    @Autowired
    com.softwarecompany.serviceportal.repositories.RequestAuditRepository auditRepository;

    @Autowired
    com.softwarecompany.serviceportal.repositories.RoleRepository roleRepository;

    @Autowired
    com.softwarecompany.serviceportal.repositories.DepartmentRepository departmentRepository;

    @Autowired
    org.springframework.security.crypto.password.PasswordEncoder encoder;

    public Map<String, Object> getSystemStats() {
        Map<String, Object> stats = new HashMap<>();

        // Count all users
        stats.put("totalUsers", userRepository.count());

        // Count just approvers
        long approverCount = userRepository.countByRole_Name(Role.RoleName.APPROVER);
        stats.put("totalApprovers", approverCount);

        // Request Stats
        List<ServiceRequest> allRequests = requestRepository.findAll();
        stats.put("totalRequests", allRequests.size());

        Map<ServiceRequest.RequestStatus, Long> statusCounts = allRequests.stream()
                .collect(Collectors.groupingBy(ServiceRequest::getStatus, Collectors.counting()));
        stats.put("statusBreakdown", statusCounts);

        Map<String, Long> deptCounts = allRequests.stream()
                .collect(Collectors.groupingBy(r -> r.getDepartment().getName(), Collectors.counting()));
        stats.put("departmentBreakdown", deptCounts);

        return stats;
    }

    public List<com.softwarecompany.serviceportal.models.User> getAllUsers() {
        return userRepository.findAll();
    }

    public List<com.softwarecompany.serviceportal.models.RequestAudit> getAllAudits() {
        return auditRepository.findAll(org.springframework.data.domain.Sort
                .by(org.springframework.data.domain.Sort.Direction.DESC, "timestamp"));
    }

    // --- User Management ---

    public com.softwarecompany.serviceportal.models.User createUser(
            com.softwarecompany.serviceportal.models.User user) {
        
        if (user.getUsername() == null || user.getUsername().trim().isEmpty()) {
            user.setUsername(user.getEmail());
        }

        if (user.getRole() != null) {
            if (user.getRole().getId() != null) {
                Role role = roleRepository.findById(user.getRole().getId())
                        .orElseThrow(() -> new RuntimeException("Role not found"));
                user.setRole(role);
            } else if (user.getRole().getName() != null) {
                Role role = roleRepository.findByName(user.getRole().getName())
                        .orElseThrow(() -> new RuntimeException("Role not found"));
                user.setRole(role);
            }
        }

        if (user.getDepartment() != null && user.getDepartment().getId() != null) {
            com.softwarecompany.serviceportal.models.Department dept = departmentRepository.findById(user.getDepartment().getId())
                    .orElse(null);
            user.setDepartment(dept);
        }

        // Encode password
        user.setPassword(encoder.encode(user.getPassword()));
        return userRepository.save(user);
    }

    public com.softwarecompany.serviceportal.models.User updateUser(Long id,
            com.softwarecompany.serviceportal.models.User userDetails) {
        return userRepository.findById(id).map(user -> {
            if (userDetails.getUsername() != null && !userDetails.getUsername().trim().isEmpty()) {
                user.setUsername(userDetails.getUsername());
            }
            user.setEmail(userDetails.getEmail());
            // Don't update password here unless specific logic exists

            if (userDetails.getRole() != null) {
                if (userDetails.getRole().getId() != null) {
                    Role role = roleRepository.findById(userDetails.getRole().getId())
                            .orElseThrow(() -> new RuntimeException("Role not found"));
                    user.setRole(role);
                } else if (userDetails.getRole().getName() != null) {
                    Role role = roleRepository.findByName(userDetails.getRole().getName())
                            .orElseThrow(() -> new RuntimeException("Role not found"));
                    user.setRole(role);
                }
            }
            
            if (userDetails.getDepartment() != null && userDetails.getDepartment().getId() != null) {
                com.softwarecompany.serviceportal.models.Department dept = departmentRepository.findById(userDetails.getDepartment().getId())
                        .orElse(null);
                user.setDepartment(dept);
            } else if (user.getRole() != null && 
                      (user.getRole().getName() == Role.RoleName.USER || 
                       user.getRole().getName() == Role.RoleName.ADMIN)) {
                // Clear department if not approver
                user.setDepartment(null);
            }

            return userRepository.save(user);
        }).orElseThrow(() -> new RuntimeException("User not found with id " + id));
    }

    public void deleteUser(Long id) {
        userRepository.deleteById(id);
    }
}
