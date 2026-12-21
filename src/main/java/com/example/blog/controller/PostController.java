
package com.example.blog.controller;

import com.example.blog.dto.PostFormDto;
import com.example.blog.dto.PostResponseDto;
import com.example.blog.service.PostService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api")
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    // CREATE POST
    @PostMapping({"/create", "/posts"})
    public ResponseEntity<PostResponseDto> createPost(
            @Valid @RequestBody PostFormDto request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(postService.createPost(request));
    }

    // GET ALL POSTS WITH SEARCH, FILTERING, SORTING AND PAGINATION
    @GetMapping("/posts")
    public Page<PostResponseDto> getAllPosts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long authorId,
            @RequestParam(required = false) Long tagId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        LocalDateTime publishedFrom =
                fromDate == null ? null : fromDate.atStartOfDay();

        LocalDateTime publishedBefore =
                toDate == null ? null : toDate.plusDays(1).atStartOfDay();

        return postService.searchPosts(
                q,
                authorId,
                tagId,
                publishedFrom,
                publishedBefore,
                buildPageable(page, size, sort)
        );
    }

    // GET SINGLE POST
    @GetMapping("/posts/{id}")
    public PostResponseDto getPostById(@PathVariable Long id) {

        return postService.getPost(id);
    }

    // UPDATE POST
    @PutMapping({"/update/{id}", "/posts/{id}"})
    public PostResponseDto updatePost(
            @PathVariable Long id,
            @Valid @RequestBody PostFormDto request) {

        return postService.updatePost(id, request);
    }

    // DELETE POST
    @DeleteMapping({"/delete/{id}", "/posts/{id}"})
    public ResponseEntity<Void> deletePost(@PathVariable Long id) {

        postService.deletePost(id);

        return ResponseEntity.noContent().build();
    }

    // PAGINATION AND SORTING
    private Pageable buildPageable(int page, int size, String sort) {

        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 10));

        Sort postSort = "oldest".equalsIgnoreCase(sort)
                ? Sort.by(
                Sort.Order.asc("publishedAt").nullsLast(),
                Sort.Order.asc("id")
        )
                : Sort.by(
                Sort.Order.desc("publishedAt").nullsLast(),
                Sort.Order.desc("id")
        );

        return PageRequest.of(safePage, safeSize, postSort);
    }
}
