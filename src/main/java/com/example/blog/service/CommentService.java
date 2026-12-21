
package com.example.blog.service;

import com.example.blog.dto.CommentFormDto;
import com.example.blog.dto.CommentResponseDto;
import com.example.blog.entity.Comment;
import com.example.blog.entity.Post;
import com.example.blog.entity.User;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.repository.CommentRepository;
import com.example.blog.repository.PostRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final BlogAuthorizationService authorizationService;

    public CommentService(
            CommentRepository commentRepository,
            PostRepository postRepository,
            BlogAuthorizationService authorizationService) {

        this.commentRepository = commentRepository;
        this.postRepository = postRepository;
        this.authorizationService = authorizationService;
    }

    public List<CommentResponseDto> getCommentsForPost(Long postId) {

        return commentRepository.findAllByPost_IdOrderByCreatedAtDesc(postId)
                .stream()
                .map(this::toResponseDto)
                .toList();
    }

    public CommentResponseDto getComment(Long id) {

        Comment comment = findComment(id);

        return toResponseDto(comment);
    }

    @Transactional
    public CommentResponseDto createComment(Long postId, CommentFormDto form) {

        Post post = postRepository.findById(postId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Post " + postId + " was not found"));

        Comment comment = new Comment();

        comment.setPost(post);
        comment.setComment(form.getComment().trim());

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        boolean isLoggedIn =
                authentication != null
                        && authentication.isAuthenticated()
                        && !(authentication instanceof AnonymousAuthenticationToken);

        if (isLoggedIn) {

            // Get name and email from the logged-in user's account
            User currentUser = authorizationService.getCurrentUser();

            comment.setName(currentUser.getName());
            comment.setEmail(currentUser.getEmail());

        } else {

            // Guest users must provide their name and email
            if (form.getName() == null || form.getName().isBlank()) {
                throw new IllegalArgumentException("Name is required");
            }

            if (form.getEmail() == null || form.getEmail().isBlank()) {
                throw new IllegalArgumentException("Email is required");
            }

            comment.setName(form.getName().trim());
            comment.setEmail(form.getEmail().trim());
        }

        return toResponseDto(commentRepository.save(comment));
    }

    @Transactional
    public CommentResponseDto updateComment(Long id, CommentFormDto form) {

        Comment comment = findComment(id);

        authorizationService.checkPostPermission(comment.getPost());

        // Update only the comment text.
        // Keep the original commenter's name and email.
        comment.setComment(form.getComment().trim());

        return toResponseDto(commentRepository.save(comment));
    }

    @Transactional
    public Long deleteComment(Long id) {

        Comment comment = findComment(id);

        authorizationService.checkPostPermission(comment.getPost());

        Long postId = comment.getPost().getId();

        commentRepository.delete(comment);

        return postId;
    }

    private Comment findComment(Long id) {

        return commentRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Comment " + id + " was not found"));
    }

    private CommentResponseDto toResponseDto(Comment comment) {

        CommentResponseDto dto = new CommentResponseDto();

        dto.setId(comment.getId());
        dto.setPostId(comment.getPost().getId());
        dto.setName(comment.getName());
        dto.setEmail(comment.getEmail());
        dto.setComment(comment.getComment());
        dto.setCreatedAt(comment.getCreatedAt());
        dto.setUpdatedAt(comment.getUpdatedAt());

        return dto;
    }
}
