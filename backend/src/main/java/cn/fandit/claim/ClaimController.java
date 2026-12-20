package cn.fandit.claim;

import cn.fandit.item.Item;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.CONFLICT;

@RestController
@RequestMapping("/api")
public class ClaimController {
    private final ClaimService service;

    public ClaimController(ClaimService service) { this.service = service; }

    public record Command(@NotNull @Pattern(regexp="APPLY|APPROVE|REJECT|RETURN") String action,
                          @Size(max=300) String proof, Long claimId) {}

    @GetMapping("/items/{id}/claim")
    public ClaimService.Claim current(@PathVariable long id) { return service.current(id); }

    @GetMapping("/my/claims")
    public List<ClaimService.Task> history(@RequestParam(defaultValue="false") boolean pending) {
        return service.history(pending);
    }

    @PostMapping("/items/{id}/claim")
    public Item change(@PathVariable long id, @Valid @RequestBody Command command) {
        if ("APPLY".equals(command.action())) return service.apply(id, command.proof());
        Long claimId = command.claimId();
        if (claimId == null) throw new ResponseStatusException(CONFLICT, "请刷新后提交当前申请编号");
        return switch (command.action()) {
            case "APPROVE" -> service.approve(id, claimId);
            case "REJECT" -> service.reject(id, claimId);
            case "RETURN" -> service.handOver(id, claimId);
            default -> throw new IllegalArgumentException("未知申请动作");
        };
    }
}
