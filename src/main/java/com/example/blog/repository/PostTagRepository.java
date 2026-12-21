package com.example.blog.repository;

import com.example.blog.entity.Post;
import com.example.blog.entity.PostTags;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PostTagRepository extends JpaRepository<PostTags, Long> {
}
