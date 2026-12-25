
package com.yash0x.blogapp.service;

import com.yash0x.blogapp.entity.Post;
import com.yash0x.blogapp.entity.Tag;
import com.yash0x.blogapp.entity.User;
import com.yash0x.blogapp.exception.ResourceNotFoundException;
import com.yash0x.blogapp.repository.PostRepository;
import com.yash0x.blogapp.repository.TagRepository;
import com.yash0x.blogapp.repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PostService {

    private final PostRepository postRepository;
    private final TagRepository tagRepository;
    private final UserRepository userRepository;

    // Inject repositories needed for posts, tags and users.
    public PostService(
            PostRepository postRepository,
            TagRepository tagRepository,
            UserRepository userRepository) {

        this.postRepository = postRepository;
        this.tagRepository = tagRepository;
        this.userRepository = userRepository;
    }

    // Resolve submitted tag IDs into existing database tags.
    private Set<Tag> resolveTags(Set<Tag> tags) {

        Set<Tag> managedTags = new HashSet<>();

        if (tags == null) {
            return managedTags;
        }

        for (Tag tag : tags) {

            Tag existingTag = tagRepository.findById(tag.getId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Tag not found: " + tag.getId()));

            managedTags.add(existingTag);
        }

        return managedTags;
    }

    // Create a post using existing database tags.
    public Post createPost(Post post) {
        post.setTags(resolveTags(post.getTags()));
        return postRepository.save(post);
    }

    // Retrieve all posts with authors and tags loaded.
    @Transactional(readOnly = true)
    public List<Post> getAllPosts() {

        // Retrieve IDs of published posts only.
        List<Long> postIds = postRepository.findAllByPublishedTrue()
                .stream()
                .map(Post::getId)
                .toList();

        // Return an empty list if no posts exist.
        if (postIds.isEmpty()) {
            return List.of();
        }

        // Fetch posts together with their authors and tags.
        return postRepository.findPostsWithTagsAndAuthorByIdIn(postIds);
    }

    // Retrieve one post and initialize its lazy relationships.
    @Transactional(readOnly = true)
    public Optional<Post> getPostById(Long id) {

        Optional<Post> optionalPost = postRepository.findById(id);

        optionalPost.ifPresent(post -> {
            post.getTags().size();
            post.getAuthor().getName();
        });

        return optionalPost;
    }

    // Search, filter, sort and paginate posts.
    @Transactional(readOnly = true)
    public Page<Post> searchPosts(
            String search,
            Long authorId,
            List<Long> tagIds,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            int start,
            int limit,
            String sortField,
            String order) {

        // Restrict page size to a maximum of 10 posts.
        limit = Math.min(Math.max(limit, 1), 10);
        start = Math.max(start, 1);

        // Convert the requested record number into a zero-based page.
        int pageNumber = (start - 1) / limit;

        // Sort posts by publication date.
        Sort sort = Sort.by(
                "desc".equalsIgnoreCase(order)
                        ? Sort.Direction.DESC
                        : Sort.Direction.ASC,
                "publishedAt"
        );

        Pageable pageable = PageRequest.of(pageNumber, limit, sort);

        // Avoid passing an empty list to the SQL IN condition.
        List<Long> selectedTags =
                tagIds == null || tagIds.isEmpty()
                        ? List.of(-1L)
                        : tagIds;

        // Run the existing search and filtering query.
        Page<Post> posts = postRepository.searchPosts(
//                search == null || search.isBlank() ? null : search.trim(),
                search == null || search.isBlank() ? "" : search.trim(),
                authorId,
                tagIds != null && !tagIds.isEmpty(),
                selectedTags,
                fromDate,
                toDate,
                pageable
        );

        // Get IDs from the current page only.
        List<Long> postIds = posts.getContent()
                .stream()
                .map(Post::getId)
                .toList();

        // No extra query is needed when the page is empty.
        if (postIds.isEmpty()) {
            return posts;
        }

        // Fetch all authors and tags for this page in one query.
        List<Post> postsWithRelations =
                postRepository.findPostsWithTagsAndAuthorByIdIn(postIds);

        // Index fetched posts by ID.
        Map<Long, Post> postsById = postsWithRelations.stream()
                .collect(Collectors.toMap(
                        Post::getId,
                        Function.identity()
                ));

        // Restore the exact order returned by the paginated query.
        List<Post> orderedPosts = postIds.stream()
                .map(postsById::get)
                .filter(post -> post != null)
                .toList();

        // Preserve the original pagination details and total count.
        return new PageImpl<>(
                orderedPosts,
                pageable,
                posts.getTotalElements()
        );
    }

    // Check whether the authenticated user can manage a post.
    private void checkPostOwnership(Post post) {

        // Get the email of the authenticated account.
        String email = SecurityContextHolder.getContext()
                .getAuthentication()
                .getName();

        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        // ADMIN can manage posts belonging to any author.
        if ("ADMIN".equals(currentUser.getRole())) {
            return;
        }

        // AUTHOR can manage only posts assigned to their account.
        if (!post.getAuthor().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException(
                    "You are not allowed to manage this post");
        }
    }

    // Public ownership check used by comment management.
    @Transactional(readOnly = true)
    public void checkPostOwnership(Long postId) {

        Post post = postRepository.findById(postId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Post not found: " + postId));

        // Reuse the same ADMIN and post-owner authorization rule.
        checkPostOwnership(post);
    }

    // Update an existing post after checking ownership.
    public Post updatePost(Long id, Post updatedPost) {

        Post existingPost = postRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Post not found: " + id));

        checkPostOwnership(existingPost);

        existingPost.setTitle(updatedPost.getTitle());
        existingPost.setExcerpt(updatedPost.getExcerpt());
        existingPost.setContent(updatedPost.getContent());
        existingPost.setAuthor(updatedPost.getAuthor());
        existingPost.setPublishedAt(updatedPost.getPublishedAt());
        existingPost.setPublished(updatedPost.isPublished());
        existingPost.setTags(resolveTags(updatedPost.getTags()));

        return postRepository.save(existingPost);
    }

    // Delete an existing post after checking ownership.
    public void deletePost(Long id) {

        Post existingPost = postRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Post not found: " + id));

        checkPostOwnership(existingPost);

        postRepository.delete(existingPost);
    }
}
