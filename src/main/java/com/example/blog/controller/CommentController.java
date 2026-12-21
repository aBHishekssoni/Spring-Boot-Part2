package com.example.blog.controller;

import com.example.blog.dto.CommentFormDto;
import com.example.blog.dto.CommentResponseDto;
import com.example.blog.service.CommentService;
import com.example.blog.service.PostService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class CommentController {

    private final CommentService commentService;
    private final PostService postService;

    public CommentController(CommentService commentService, PostService postService) {
        this.commentService = commentService;
        this.postService = postService;
    }

    @PostMapping("/posts/{postId}/comments")
    public String createComment(@PathVariable Long postId,
                                @Valid @ModelAttribute("commentForm") CommentFormDto form,
                                BindingResult bindingResult,
                                Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("post", postService.getPost(postId));
            model.addAttribute("comments", commentService.getCommentsForPost(postId));
            return "post";
        }
        commentService.createComment(postId, form);
        return "redirect:/posts/" + postId + "#comments";
    }

    @GetMapping("/comments/{id}/edit")
    public String showEditCommentForm(@PathVariable Long id, Model model) {
        CommentResponseDto comment = commentService.getComment(id);
        model.addAttribute("comment", comment);
        model.addAttribute("commentForm", toFormDto(comment));
        return "comment-form";
    }

    @PostMapping("/comments/{id}/edit")
    public String updateComment(@PathVariable Long id,
                                @Valid @ModelAttribute("commentForm") CommentFormDto form,
                                BindingResult bindingResult,
                                Model model) {
        CommentResponseDto existing = commentService.getComment(id);
        if (bindingResult.hasErrors()) {
            model.addAttribute("comment", existing);
            return "comment-form";
        }
        CommentResponseDto updated = commentService.updateComment(id, form);
        return "redirect:/posts/" + updated.getPostId() + "#comments";
    }

    @PostMapping("/comments/{id}/delete")
    public String deleteComment(@PathVariable Long id) {
        Long postId = commentService.deleteComment(id);
        return "redirect:/posts/" + postId + "#comments";
    }

    private CommentFormDto toFormDto(CommentResponseDto comment) {
        CommentFormDto form = new CommentFormDto();
        form.setName(comment.getName());
        form.setEmail(comment.getEmail());
        form.setComment(comment.getComment());
        return form;
    }
}