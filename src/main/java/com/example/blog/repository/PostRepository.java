
package com.example.blog.repository;

import com.example.blog.entity.Post;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PostRepository
        extends JpaRepository<Post, Long>,
        JpaSpecificationExecutor<Post> {

    @EntityGraph(attributePaths = {
            "user",
            "postTags",
            "postTags.tag"
    })
    @Query("SELECT p FROM Post p WHERE p.id = :id")
    Optional<Post> findDetailsById(@Param("id") Long id);
}
