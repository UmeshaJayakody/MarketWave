package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.*;
import org.motionstack.marketwave.advertisementservice.model.BlogPost;
import org.motionstack.marketwave.advertisementservice.model.BlogTag;
import org.motionstack.marketwave.advertisementservice.repository.BlogPostRepository;
import org.motionstack.marketwave.advertisementservice.repository.BlogTagRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class BlogController {

    private final BlogPostRepository postRepo;
    private final BlogTagRepository tagRepo;
    private final DtoMapper mapper;

    @GetMapping("/api/blog/posts")
    public Page<BlogPostResponse> getPosts(@PageableDefault(size = 20) Pageable pageable) {
        return postRepo.findByStatus("PUBLISHED", pageable).map(p -> mapper.toResponse(p));
    }

    @GetMapping("/api/blog/posts/{slug}")
    public BlogPostResponse getBySlug(@PathVariable String slug) {
        BlogPost post = postRepo.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        post.setViews(post.getViews() + 1);
        postRepo.save(post);
        return mapper.toResponse(post);
    }

    @GetMapping("/api/blog/tags")
    public List<BlogTagResponse> getTags() {
        return tagRepo.findAll().stream().map(mapper::toResponse).collect(Collectors.toList());
    }

    @PostMapping("/api/admin/blog/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public BlogPostResponse create(@Valid @RequestBody BlogPostRequest req, Authentication auth) {
        UUID authorId = UUID.fromString(auth.getName());
        if (req.getSlug() == null || req.getSlug().isBlank()) {
            req.setSlug(generateSlug(req.getTitle()));
        }
        BlogPost entity = mapper.toEntity(req, authorId);
        if ("PUBLISHED".equals(entity.getStatus()) && entity.getPublishedAt() == null) {
            entity.setPublishedAt(Instant.now());
        }
        return mapper.toResponse(postRepo.save(entity));
    }

    @PatchMapping("/api/admin/blog/posts/{id}")
    public BlogPostResponse update(@PathVariable UUID id, @RequestBody BlogPostRequest req, Authentication auth) {
        BlogPost post = postRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (req.getTitle() != null) post.setTitle(req.getTitle());
        if (req.getExcerpt() != null) post.setExcerpt(req.getExcerpt());
        if (req.getContent() != null) post.setContent(req.getContent());
        if (req.getCoverImageUrl() != null) post.setCoverImageUrl(req.getCoverImageUrl());
        if (req.getStatus() != null) {
            if ("PUBLISHED".equals(req.getStatus()) && post.getPublishedAt() == null) {
                post.setPublishedAt(Instant.now());
            }
            post.setStatus(req.getStatus());
        }
        return mapper.toResponse(postRepo.save(post));
    }

    @DeleteMapping("/api/admin/blog/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        postRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        postRepo.deleteById(id);
    }

    @PostMapping("/api/admin/blog/tags")
    @ResponseStatus(HttpStatus.CREATED)
    public BlogTagResponse createTag(@Valid @RequestBody BlogTagRequest req) {
        BlogTag tag = mapper.toEntity(req);
        return mapper.toResponse(tagRepo.save(tag));
    }

    private String generateSlug(String title) {
        String base = title.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (!postRepo.existsBySlug(base)) return base;
        int i = 1;
        while (postRepo.existsBySlug(base + "-" + i)) i++;
        return base + "-" + i;
    }
}
