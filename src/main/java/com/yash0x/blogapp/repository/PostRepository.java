
        package com.yash0x.blogapp.repository;

import com.yash0x.blogapp.entity.Post;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {

    // Retrieve only posts that are published and publicly visible.
    List<Post> findAllByPublishedTrue();


    // Search posts and apply the required optional filters.
    //
    // Approach:
    // 1. Retrieve the selected page of posts and count matching posts.
    // 2. Fetch authors and tags for only those selected post IDs.

    @Query(
            value = """
            SELECT DISTINCT p
            FROM Post p
            JOIN p.author a
            LEFT JOIN p.tags t
            WHERE
                p.published = true
                AND (:authorId IS NULL OR a.id = :authorId)
                AND (:filterTags = false OR t.id IN :tagIds)
                AND (
                    CAST(:fromDate AS LocalDateTime) IS NULL
                    OR p.publishedAt >= :fromDate
                )
                AND (
                    CAST(:toDate AS LocalDateTime) IS NULL
                    OR p.publishedAt <= :toDate
                )
                AND (
                    :search = ''
                    OR LOWER(p.title) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(p.content) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(p.excerpt) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(t.name) LIKE LOWER(CONCAT('%', :search, '%'))
                )
            """,

            countQuery = """
            SELECT COUNT(DISTINCT p.id)
            FROM Post p
            JOIN p.author a
            LEFT JOIN p.tags t
            WHERE
                p.published = true
                AND (:authorId IS NULL OR a.id = :authorId)
                AND (:filterTags = false OR t.id IN :tagIds)
                AND (
                    CAST(:fromDate AS LocalDateTime) IS NULL
                    OR p.publishedAt >= :fromDate
                )
                AND (
                    CAST(:toDate AS LocalDateTime) IS NULL
                    OR p.publishedAt <= :toDate
                )
                AND (
                    :search = ''
                    OR LOWER(p.title) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(p.content) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(p.excerpt) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(t.name) LIKE LOWER(CONCAT('%', :search, '%'))
                )
            """
    )
    Page<Post> searchPosts(
            @Param("search") String search,
            @Param("authorId") Long authorId,
            @Param("filterTags") boolean filterTags,
            @Param("tagIds") List<Long> tagIds,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );


    // Fetch authors and tags for the selected page in one bulk query.
    // Pagination is deliberately not applied to this collection fetch.
    @Query("""
           SELECT DISTINCT p
           FROM Post p
           JOIN FETCH p.author
           LEFT JOIN FETCH p.tags
           WHERE p.id IN :postIds
           """)
    List<Post> findPostsWithTagsAndAuthorByIdIn(
            @Param("postIds") List<Long> postIds
    );
}
