
package com.example.blog.service;

import com.example.blog.dto.PostFormDto;
import com.example.blog.dto.PostResponseDto;
import com.example.blog.entity.Post;
import com.example.blog.entity.PostTags;
import com.example.blog.entity.Tag;
import com.example.blog.entity.User;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.repository.PostRepository;
import com.example.blog.repository.TagRepository;
import com.example.blog.repository.UserRepository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final TagRepository tagRepository;
    private final BlogAuthorizationService authorizationService;

    public PostService(PostRepository postRepository,
                       UserRepository userRepository,
                       TagRepository tagRepository, BlogAuthorizationService authorizationService) {

        this.postRepository = postRepository;
        this.userRepository = userRepository;
        this.tagRepository = tagRepository;
        this.authorizationService = authorizationService;
    }


    public Page<PostResponseDto> searchPosts(
            String searchTerm,
            Long authorId,
            Long tagId,
            LocalDateTime publishedFrom,
            LocalDateTime publishedBefore,
            Pageable pageable) {

        String searchPattern = null;

        if (searchTerm != null && !searchTerm.isBlank()) {
            searchPattern = "%"
                    + searchTerm.trim().toLowerCase(Locale.ROOT)
                    + "%";
        }

        final String pattern = searchPattern;

        Specification<Post> specification = (root, query, cb) -> {

            List<Predicate> predicates = new ArrayList<>();

            // 1. Filter by author
            if (authorId != null) {
                predicates.add(
                        cb.equal(
                                root.get("user").get("id"),
                                authorId
                        )
                );
            }

            // 2. Filter by tag
            if (tagId != null) {

                Subquery<Integer> tagQuery =
                        query.subquery(Integer.class);

                Root<PostTags> postTag =
                        tagQuery.from(PostTags.class);

                tagQuery.select(cb.literal(1));

                tagQuery.where(
                        cb.equal(
                                postTag.get("post").get("id"),
                                root.get("id")
                        ),
                        cb.equal(
                                postTag.get("tag").get("id"),
                                tagId
                        )
                );

                predicates.add(cb.exists(tagQuery));
            }

            // 3. Filter by starting publication date
            if (publishedFrom != null) {

                predicates.add(
                        cb.greaterThanOrEqualTo(
                                root.<LocalDateTime>get("publishedAt"),
                                publishedFrom
                        )
                );
            }

            // 4. Filter by ending publication date
            if (publishedBefore != null) {

                predicates.add(
                        cb.lessThan(
                                root.<LocalDateTime>get("publishedAt"),
                                publishedBefore
                        )
                );
            }

            // 5. Search title, content, author and tags
            if (pattern != null) {

                Join<Post, User> user =
                        root.join("user", JoinType.LEFT);

                Predicate titleSearch = cb.like(
                        cb.lower(root.<String>get("title")),
                        pattern
                );

                Predicate contentSearch = cb.like(
                        cb.lower(root.<String>get("content")),
                        pattern
                );

                Predicate authorSearch = cb.like(
                        cb.lower(user.<String>get("name")),
                        pattern
                );

                // Search tag names
                Subquery<Integer> searchTagQuery =
                        query.subquery(Integer.class);

                Root<PostTags> postTag =
                        searchTagQuery.from(PostTags.class);

                searchTagQuery.select(cb.literal(1));

                searchTagQuery.where(
                        cb.equal(
                                postTag.get("post").get("id"),
                                root.get("id")
                        ),
                        cb.like(
                                cb.lower(
                                        postTag.get("tag").<String>get("name")
                                ),
                                pattern
                        )
                );

                Predicate tagSearch =
                        cb.exists(searchTagQuery);

                predicates.add(
                        cb.or(
                                titleSearch,
                                contentSearch,
                                authorSearch,
                                tagSearch
                        )
                );
            }

            return cb.and(
                    predicates.toArray(new Predicate[0])
            );
        };

        // Fetch filtered posts with pagination
        Page<Post> posts =
                postRepository.findAll(specification, pageable);

        return posts.map(this::toResponseDto);
    }



    public PostResponseDto getPost(Long id) {

        Post post = postRepository.findDetailsById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Post " + id + " was not found"
                        ));

        return toResponseDto(post);
    }



    @Transactional
    public PostResponseDto createPost(PostFormDto form) {

        Post post = new Post();

        User author;

        if (authorizationService.isAdmin()
                && form.getAuthorId() != null) {

            // Admin can select the author.
            author = userRepository.findById(form.getAuthorId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("Author was not found"));

        } else {

            // Normal users create posts under their own account.
            // If an admin does not select an author, use the admin account.
            author = authorizationService.getCurrentUser();
        }

        applyForm(post, form, author);

        post = postRepository.save(post);

        replaceTags(post, form.getTagNames());

        return toResponseDto(postRepository.save(post));
    }

    @Transactional
    public PostResponseDto updatePost(Long id, PostFormDto form) {

        Post post = postRepository.findDetailsById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Post " + id + " was not found"));

        // Admin can edit any post; an author can edit only their own post.
        authorizationService.checkPostPermission(post);

        User author;

        if (authorizationService.isAdmin()
                && form.getAuthorId() != null) {

            // Admin selected a new author.
            author = userRepository.findById(form.getAuthorId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("Author was not found"));

        } else {

            // Preserve the existing author if no author was submitted.
            // This also prevents normal authors from changing ownership.
            author = post.getUser();
        }

        applyForm(post, form, author);

        replaceTags(post, form.getTagNames());

        return toResponseDto(postRepository.save(post));
    }


    @Transactional
    public void deletePost(Long id) {

        Post post = postRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Post " + id + " was not found"));

        authorizationService.checkPostPermission(post);

        postRepository.delete(post);
    }



    private void applyForm(Post post, PostFormDto form, User author) {

        post.setTitle(form.getTitle().trim());
        post.setContent(form.getContent().trim());
        post.setExcerpt(generateExcerpt(form.getContent()));
        post.setUser(author);

        post.setPublished(Boolean.TRUE.equals(form.getPublished()));

        LocalDateTime publishDate = form.getPublishedAt();

        if (Boolean.TRUE.equals(form.getPublished()) && publishDate == null) {
            publishDate = LocalDateTime.now();
        }

        post.setPublishedAt(publishDate);
    }



    private void replaceTags(Post post, String commaSeparatedNames) {

        // Step 1: Get the tags submitted by the user
        List<String> newTagNames = parseTagNames(commaSeparatedNames);

        // Step 2: Store submitted tag names in lowercase
        Set<String> requestedNames = new HashSet<>();

        for (String name : newTagNames) {
            requestedNames.add(name.toLowerCase(Locale.ROOT));
        }

        // Step 3: Store existing PostTags relationships
        Map<String, PostTags> existingLinks = new HashMap<>();

        for (PostTags postTag : post.getPostTags()) {

            String existingName = postTag.getTag()
                    .getName()
                    .toLowerCase(Locale.ROOT);

            existingLinks.put(existingName, postTag);
        }

        // Step 4: Remove only those relationships
        // whose tags are no longer selected
        Iterator<PostTags> iterator = post.getPostTags().iterator();

        while (iterator.hasNext()) {

            PostTags postTag = iterator.next();

            String existingName = postTag.getTag()
                    .getName()
                    .toLowerCase(Locale.ROOT);

            if (!requestedNames.contains(existingName)) {
                iterator.remove();
            }
        }

        // Step 5: Add only new tag relationships
        for (String tagName : newTagNames) {

            String normalizedName = tagName.toLowerCase(Locale.ROOT);

            // Skip tags that are already connected to this post
            if (existingLinks.containsKey(normalizedName)) {
                continue;
            }

            // Find existing tag or create a new tag
            Tag tag = tagRepository.findByNameIgnoreCase(tagName)
                    .orElseGet(() -> {

                        Tag newTag = new Tag();
                        newTag.setName(tagName);

                        return tagRepository.save(newTag);
                    });

            // Create new relationship
            PostTags postTag = new PostTags();

            postTag.setPost(post);
            postTag.setTag(tag);

            post.getPostTags().add(postTag);
        }
    }




    private List<String> parseTagNames(String rawNames) {

        Map<String, String> uniqueNames = new LinkedHashMap<>();

        if (rawNames == null || rawNames.isBlank()) {
            return new ArrayList<>();
        }

        for (String rawName : rawNames.split(",")) {

            String name = rawName.trim();

            if (!name.isEmpty()) {

                uniqueNames.putIfAbsent(
                        name.toLowerCase(Locale.ROOT),
                        name
                );
            }
        }

        return new ArrayList<>(uniqueNames.values());
    }



    private String generateExcerpt(String content) {

        if (content == null || content.isBlank()) {
            return "";
        }

        String cleanContent =
                content.trim().replaceAll("\\s+", " ");

        if (cleanContent.length() <= 200) {
            return cleanContent;
        }

        return cleanContent.substring(0, 200).trim() + "...";
    }



    private PostResponseDto toResponseDto(Post post) {

        PostResponseDto dto = new PostResponseDto();

        dto.setId(post.getId());
        dto.setTitle(post.getTitle());
        dto.setExcerpt(post.getExcerpt());
        dto.setContent(post.getContent());
        dto.setPublishedAt(post.getPublishedAt());
        dto.setPublished(post.getPublished());
        dto.setCreatedAt(post.getCreatedAt());
        dto.setUpdatedAt(post.getUpdatedAt());

        if (post.getUser() != null) {

            dto.setAuthorId(post.getUser().getId());

            dto.setAuthorName(post.getUser().getName());
        }

        List<String> tagNames = post.getPostTags().stream()
                .map(postTag -> postTag.getTag().getName())
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        dto.setTags(tagNames);

        return dto;
    }

    public void checkEditPermission(Long id) {

        Post post = postRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Post " + id + " was not found"));

        authorizationService.checkPostPermission(post);
    }

}
