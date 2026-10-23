package com.fincontrol.tag;

import com.fincontrol.shared.security.AuthenticatedUser;
import com.fincontrol.tag.TagService.TagRequest;
import com.fincontrol.tag.TagService.TagResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Tags")
@RestController
@RequestMapping("/api/tags")
@RequiredArgsConstructor
public class TagController {

  private final TagService service;

  @GetMapping
  public List<TagResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
    return service.list(user.id());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public TagResponse create(
      @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody TagRequest request) {
    return service.create(user.id(), request);
  }

  @PutMapping("/{id}")
  public TagResponse update(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody TagRequest request) {
    return service.update(user.id(), id, request);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    service.delete(user.id(), id);
  }
}
