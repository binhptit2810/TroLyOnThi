package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/courses/trash")
public class TrashController {
    private final TrashService trash;

    public TrashController(TrashService trash) {
        this.trash = trash;
    }

    @GetMapping
    public List<TrashService.Item> list(@AuthenticationPrincipal UserPrincipal user) {
        return trash.list(user.getId());
    }

    @PostMapping("/{kind}/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@AuthenticationPrincipal UserPrincipal user, @PathVariable TrashService.Kind kind,
                        @PathVariable long id) {
        trash.restore(user.getId(), kind, id);
    }
}
