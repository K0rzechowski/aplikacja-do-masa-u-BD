package emino.backend.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import emino.backend.exception.AccessDeniedException;
import emino.backend.models.Admin;
import emino.backend.models.Employee;
import emino.backend.models.User;
import emino.backend.store.AdminStore;
import emino.backend.store.EmployeeStore;
import emino.backend.store.UserStore;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SecurityService {
    private final AdminStore adminRepository;
    private final EmployeeStore employeeRepository;
    private final UserStore userRepository;

    public Admin getCurrentAdmin() {
        Authentication authentication;
        authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Brak uwierzytelnienia");
        }

        String email = authentication.getName();
        return adminRepository.findByEmail(email).stream()
                .findFirst()
                .orElseThrow(() -> new AccessDeniedException("Nie znaleziono danego administratora"));
    }

    public Employee getCurrentEmployee() {
        Authentication authentication;
        authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Brak uwierzytelnienia");
        }

        String email = authentication.getName();
        return employeeRepository.findByEmail(email)
                .orElseThrow(() -> new AccessDeniedException("Nie znaleziono danego pracownika"));
    }

    public User getCurrentUser() {
        Authentication authentication;
        authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Brak uwierzytelnienia");
        }

        String email = authentication.getName();
        return userRepository.findByEmail(email)
            .orElseThrow(() -> new AccessDeniedException("Nie znaleziono danego użytkownika"));
    }

    public Long getCurrentUserId() {
        return getCurrentUser().getId();
    }
}