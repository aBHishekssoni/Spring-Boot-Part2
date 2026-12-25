package com.example.blog.controller;

import com.example.blog.dto.CommentFormDto;
import com.example.blog.dto.PostFormDto;
import com.example.blog.dto.PostResponseDto;
import com.example.blog.entity.User;
import com.example.blog.repository.TagRepository;
import com.example.blog.repository.UserRepository;
import com.example.blog.service.CommentService;
import com.example.blog.service.PostService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Controller
public class HomeController {

    private static final int PAGE_SIZE = 10;

    private final PostService postService;
    private final CommentService commentService;
    private final UserRepository userRepository;
    private final TagRepository tagRepository;

    public HomeController(
            PostService postService,
            CommentService commentService,
            UserRepository userRepository,
            TagRepository tagRepository) {

        this.postService = postService;
        this.commentService = commentService;
        this.userRepository = userRepository;
        this.tagRepository = tagRepository;
    }

    // HOME PAGE
    @GetMapping("/")
    public String home(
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
            Model model) {

        LocalDateTime publishedFrom =
                fromDate == null ? null : fromDate.atStartOfDay();

        LocalDateTime publishedBefore =
                toDate == null ? null : toDate.plusDays(1).atStartOfDay();

        Page<PostResponseDto> posts = postService.searchPosts(
                q,
                authorId,
                tagId,
                publishedFrom,
                publishedBefore,
                buildPageable(page, sort)
        );

        model.addAttribute("posts", posts);
        model.addAttribute("users",
                userRepository.findAllByOrderByNameAsc());
        model.addAttribute("tags",
                tagRepository.findAllByOrderByNameAsc());

        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("authorId", authorId);
        model.addAttribute("tagId", tagId);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("sort", sort);

        return "index";
    }

    // POST DETAILS PAGE
    @GetMapping("/posts/{id}")
    public String postDetails(@PathVariable Long id, Model model) {

        model.addAttribute("post", postService.getPost(id));
        model.addAttribute("comments",
                commentService.getCommentsForPost(id));
        model.addAttribute("commentForm", new CommentFormDto());

        return "post";
    }

    // SHOW CREATE POST FORM
    @GetMapping("/newpost")
    public String showPostForm(
            Model model,
            Authentication authentication) {

        model.addAttribute("postForm", new PostFormDto());
        model.addAttribute("editMode", false);

        addUsersForAdmin(model, authentication);

        return "post-form";
    }

    // CREATE POST
    @PostMapping("/newpost")
    public String createPost(
            @Valid @ModelAttribute("postForm") PostFormDto form,
            BindingResult bindingResult,
            Model model,
            Authentication authentication) {

        if (bindingResult.hasErrors()) {

            model.addAttribute("editMode", false);
            addUsersForAdmin(model, authentication);

            return "post-form";
        }

        postService.createPost(form);

        return "redirect:/";
    }

    // SHOW EDIT POST FORM
    @GetMapping("/edit/{id}")
    public String showEditForm(
            @PathVariable Long id,
            Model model,
            Authentication authentication) {

        // Check whether the current user can edit this post.
        postService.checkEditPermission(id);

        PostResponseDto post = postService.getPost(id);

        model.addAttribute("postForm", toFormDto(post));
        model.addAttribute("editMode", true);
        model.addAttribute("postId", id);

        addUsersForAdmin(model, authentication);

        return "post-form";
    }

    // UPDATE POST
    @PostMapping("/edit/{id}")
    public String updatePost(
            @PathVariable Long id,
            @Valid @ModelAttribute("postForm") PostFormDto form,
            BindingResult bindingResult,
            Model model,
            Authentication authentication) {

        if (bindingResult.hasErrors()) {

            model.addAttribute("editMode", true);
            model.addAttribute("postId", id);

            addUsersForAdmin(model, authentication);

            return "post-form";
        }

        postService.updatePost(id, form);

        return "redirect:/posts/" + id;
    }

    // DELETE POST
    @PostMapping("/delete/{id}")
    public String deletePost(@PathVariable Long id) {

        postService.deletePost(id);

        return "redirect:/";
    }

    // PAGINATION AND SORTING
    private Pageable buildPageable(int requestedPage, String sort) {

        int safePage = Math.max(requestedPage, 0);

        Sort postSort;

        if ("oldest".equalsIgnoreCase(sort)) {

            postSort = Sort.by(
                    Sort.Order.asc("publishedAt").nullsLast(),
                    Sort.Order.asc("id")
            );

        } else {

            postSort = Sort.by(
                    Sort.Order.desc("publishedAt").nullsLast(),
                    Sort.Order.desc("id")
            );
        }

        return PageRequest.of(safePage, PAGE_SIZE, postSort);
    }

    // ADD AUTHOR LIST ONLY FOR ADMINS
    private void addUsersForAdmin(
            Model model,
            Authentication authentication) {

        if (isAdminUser(authentication)) {
            model.addAttribute(
                    "users",
                    userRepository.findAllByOrderByNameAsc()
            );
        }
    }

    private boolean isAdminUser(Authentication authentication) {

        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)
                && authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    // CONVERT RESPONSE DTO TO FORM DTO
    private PostFormDto toFormDto(PostResponseDto post) {

        PostFormDto form = new PostFormDto();

        form.setTitle(post.getTitle());
        form.setContent(post.getContent());

        // Important: prepopulate the existing author for admin editing.
        form.setAuthorId(post.getAuthorId());

        form.setPublishedAt(post.getPublishedAt());
        form.setPublished(post.getPublished());
        form.setTagNames(String.join(", ", post.getTags()));

        return form;
    }

    // GET LOGGED-IN USER'S DISPLAY NAME
    @ModelAttribute("currentUserName")
    public String getCurrentUserName(Authentication authentication) {

        if (!isLoggedIn(authentication)) {
            return null;
        }

        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .map(User::getName)
                .orElse(authentication.getName());
    }

    // GET LOGGED-IN USER'S ID
    @ModelAttribute("currentUserId")
    public Long getCurrentUserId(Authentication authentication) {

        if (!isLoggedIn(authentication)) {
            return null;
        }

        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .map(User::getId)
                .orElse(null);
    }

    // CHECK WHETHER LOGGED-IN USER IS ADMIN
    @ModelAttribute("isAdmin")
    public boolean isAdmin(Authentication authentication) {
        return isAdminUser(authentication);
    }

    // CHECK WHETHER A USER IS LOGGED IN
    @ModelAttribute("isAuthenticated")
    public boolean isAuthenticated(Authentication authentication) {
        return isLoggedIn(authentication);
    }

    // GET LOGGED-IN USER'S EMAIL
    @ModelAttribute("currentUserEmail")
    public String getCurrentUserEmail(Authentication authentication) {

        if (!isLoggedIn(authentication)) {
            return null;
        }

        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .map(User::getEmail)
                .orElse(null);
    }

    private boolean isLoggedIn(Authentication authentication) {

        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }
}