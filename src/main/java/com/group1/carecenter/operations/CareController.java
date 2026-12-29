package com.group1.carecenter.operations;

import com.group1.carecenter.auth.ApiGuard.AdminOnly;
import com.group1.carecenter.auth.ApiGuard;
import com.group1.carecenter.auth.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class CareController {
    public record LoginRequest(@NotBlank @Size(max=40) String username, @NotBlank @Size(max=72) String password) {}
    public record ResidentRequest(@NotBlank @Size(max=80) String name, @Min(1) @Max(3) int careLevel) {}
    public record BedRequest(@NotBlank @Size(max=40) String label) {}
    public record AdmitRequest(@Positive long residentId, @Positive long bedId) {}
    public record RecordRequest(@Positive long residentId, @NotBlank @Size(max=500) String note) {}
    private final CareService care;
    private final SessionService sessions;
    public CareController(CareService care, SessionService sessions) { this.care = care; this.sessions = sessions; }
    private String actor(HttpServletRequest request) { return ((SessionService.Identity)request.getAttribute("identity")).username(); }
    @PostMapping("/login")
    public SessionService.Login login(@Valid @RequestBody LoginRequest body) { return sessions.login(body.username(),body.password()); }
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) { sessions.logout(ApiGuard.token(request)); }
    @GetMapping("/me")
    public SessionService.Identity me(HttpServletRequest request) { return (SessionService.Identity)request.getAttribute("identity"); }
    @GetMapping("/summary") public CareService.Summary summary() { return care.summary(); }
    @GetMapping("/residents")
    public Object residents(@RequestParam(defaultValue="0") int offset, @RequestParam(defaultValue="50") int limit) {
        if (offset < 0 || limit < 1 || limit > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pagination");
        return care.residents(offset,limit);
    }
    @AdminOnly @PostMapping("/residents") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Long> resident(@Valid @RequestBody ResidentRequest body, HttpServletRequest request) {
        return Map.of("id",care.createResident(body.name(),body.careLevel(),actor(request)));
    }
    @AdminOnly @PutMapping("/residents/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateResident(@PathVariable long id, @Valid @RequestBody ResidentRequest body, HttpServletRequest request) {
        care.updateResident(id,body.name(),body.careLevel(),actor(request));
    }
    @GetMapping("/beds") public Object beds() { return care.beds(); }
    @AdminOnly @PostMapping("/beds") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Long> bed(@Valid @RequestBody BedRequest body, HttpServletRequest request) {
        return Map.of("id",care.createBed(body.label(),actor(request)));
    }
    @AdminOnly @PutMapping("/beds/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateBed(@PathVariable long id, @Valid @RequestBody BedRequest body, HttpServletRequest request) {
        care.updateBed(id,body.label(),actor(request));
    }
    @GetMapping("/stays") public Object stays() { return care.stays(); }
    @AdminOnly @PostMapping("/stays") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Long> admit(@Valid @RequestBody AdmitRequest body, HttpServletRequest request) {
        return Map.of("id",care.admit(body.residentId(),body.bedId(),actor(request)));
    }
    @AdminOnly @PostMapping("/stays/{id}/discharge") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void discharge(@PathVariable long id, HttpServletRequest request) { care.discharge(id,actor(request)); }
    @GetMapping("/records") public Object records() { return care.records(); }
    @PostMapping("/records") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Long> record(@Valid @RequestBody RecordRequest body, HttpServletRequest request) {
        return Map.of("id",care.addRecord(body.residentId(),body.note(),actor(request)));
    }
}
