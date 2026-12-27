package antoniosanp.workload.controller;

import antoniosanp.workload.dto.TrainerWorkloadSummaryResponse;
import antoniosanp.workload.dto.WorkloadUpdateRequest;
import antoniosanp.workload.service.WorkloadService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/workloads")
@Validated
public class WorkloadController {

    private final WorkloadService workloadService;

    public WorkloadController(WorkloadService workloadService) {
        this.workloadService = workloadService;
    }

    @PostMapping
    public ResponseEntity<Void> updateWorkload(@Valid @RequestBody WorkloadUpdateRequest request) {
        workloadService.updateWorkload(request);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{username}")
    public ResponseEntity<TrainerWorkloadSummaryResponse> getSummary(
            @PathVariable("username") String username,
            @RequestParam(name = "year", required = false) Integer year,
            @RequestParam(name = "month", required = false) @Min(1) @Max(12) Integer month,
            Authentication authentication
    ) {
        verifyAccess(authentication, username);
        return ResponseEntity.ok(workloadService.getSummary(username, year, month));
    }

    private void verifyAccess(Authentication authentication, String targetUsername) {
        if (authentication == null) {
            throw new AccessDeniedException("Access denied");
        }
        boolean isService = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SERVICE".equals(a.getAuthority()));
        if (!isService && !targetUsername.equals(authentication.getName())) {
            throw new AccessDeniedException("Trainers can only access their own workload summary");
        }
    }
}
