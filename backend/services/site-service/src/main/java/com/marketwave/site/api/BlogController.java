package com.marketwave.site.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.site.application.BlogService;
import com.marketwave.site.application.StoreViews.BlogPostView;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** A store's blog, for its staff. */
@RestController
@RequestMapping("/api/v1/stores/{storeId}/posts")
@Tag(name = "Store blog")
public class BlogController {

    private final BlogService blog;

    public BlogController(BlogService blog) {
        this.blog = blog;
    }

    public record PostRequest(@NotBlank @Size(min = 4, max = 160) String title, @Size(max = 300) String excerpt,
                              @NotBlank @Size(max = 20_000) String body, @Size(max = 500) String coverUrl) {
    }

    @GetMapping
    List<BlogPostView> list(AuthenticatedUser user, @PathVariable UUID storeId) {
        return blog.list(user, storeId);
    }

    @PostMapping
    ResponseEntity<BlogPostView> create(AuthenticatedUser user, @PathVariable UUID storeId, @Valid @RequestBody PostRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(blog.create(user, storeId, input(body)));
    }

    @PutMapping("/{postId}")
    BlogPostView update(AuthenticatedUser user, @PathVariable UUID storeId, @PathVariable UUID postId,
                        @Valid @RequestBody PostRequest body) {
        return blog.update(user, storeId, postId, input(body));
    }

    @PostMapping("/{postId}/publish")
    BlogPostView publish(AuthenticatedUser user, @PathVariable UUID storeId, @PathVariable UUID postId) {
        return blog.publish(user, storeId, postId, true);
    }

    @PostMapping("/{postId}/unpublish")
    BlogPostView unpublish(AuthenticatedUser user, @PathVariable UUID storeId, @PathVariable UUID postId) {
        return blog.publish(user, storeId, postId, false);
    }

    @DeleteMapping("/{postId}")
    ResponseEntity<Void> delete(AuthenticatedUser user, @PathVariable UUID storeId, @PathVariable UUID postId) {
        blog.delete(user, storeId, postId);
        return ResponseEntity.noContent().build();
    }

    private static BlogService.PostInput input(PostRequest body) {
        return new BlogService.PostInput(body.title(), body.excerpt(), body.body(), body.coverUrl());
    }
}
