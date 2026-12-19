package com.innowise.orderservice.repository.specification;

import com.innowise.orderservice.model.Order;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderSpecificationTest {

    @Mock
    private Root<Order> root;

    @Mock
    private CriteriaQuery<?> query;

    @Mock
    private CriteriaBuilder criteriaBuilder;

    @Test
    void hasStatuses_whenNull_shouldReturnConjunction() {
        Predicate conjunction = mock(Predicate.class);
        when(criteriaBuilder.conjunction()).thenReturn(conjunction);

        Specification<Order> specification = OrderSpecification.hasStatuses(null);
        Predicate result = specification.toPredicate(root, query, criteriaBuilder);

        assertSame(conjunction, result);
    }

    @Test
    void hasStatuses_whenValues_shouldReturnInPredicate() {
        Path statusPath = mock(Path.class);
        Predicate inPredicate = mock(Predicate.class);
        when(root.get("status")).thenReturn(statusPath);
        when(statusPath.in(List.of("NEW", "PAID"))).thenReturn(inPredicate);

        Specification<Order> specification = OrderSpecification.hasStatuses(List.of("NEW", "PAID"));
        Predicate result = specification.toPredicate(root, query, criteriaBuilder);

        assertSame(inPredicate, result);
    }

    @Test
    void createdBetween_whenBothNull_shouldReturnConjunction() {
        Predicate conjunction = mock(Predicate.class);
        when(criteriaBuilder.conjunction()).thenReturn(conjunction);

        Specification<Order> specification = OrderSpecification.createdBetween(null, null);
        Predicate result = specification.toPredicate(root, query, criteriaBuilder);

        assertSame(conjunction, result);
    }

    @Test
    void createdBetween_whenFromOnly_shouldUseGreaterThanOrEqual() {
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Path createdAt = mock(Path.class);
        Predicate predicate = mock(Predicate.class);
        when(root.get("createdAt")).thenReturn(createdAt);
        when(criteriaBuilder.greaterThanOrEqualTo(createdAt, from)).thenReturn(predicate);

        Specification<Order> specification = OrderSpecification.createdBetween(from, null);
        Predicate result = specification.toPredicate(root, query, criteriaBuilder);

        assertSame(predicate, result);
    }

    @Test
    void createdBetween_whenToOnly_shouldUseLessThanOrEqual() {
        Instant to = Instant.parse("2026-01-01T00:00:00Z");
        Path createdAt = mock(Path.class);
        Predicate predicate = mock(Predicate.class);
        when(root.get("createdAt")).thenReturn(createdAt);
        when(criteriaBuilder.lessThanOrEqualTo(createdAt, to)).thenReturn(predicate);

        Specification<Order> specification = OrderSpecification.createdBetween(null, to);
        Predicate result = specification.toPredicate(root, query, criteriaBuilder);

        assertSame(predicate, result);
    }

    @Test
    void createdBetween_whenBothProvided_shouldUseBetween() {
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Instant to = Instant.parse("2026-01-02T00:00:00Z");
        Path createdAt = mock(Path.class);
        Predicate predicate = mock(Predicate.class);
        when(root.get("createdAt")).thenReturn(createdAt);
        when(criteriaBuilder.between(createdAt, from, to)).thenReturn(predicate);

        Specification<Order> specification = OrderSpecification.createdBetween(from, to);
        Predicate result = specification.toPredicate(root, query, criteriaBuilder);

        assertSame(predicate, result);
    }

    @Test
    void notDeleted_shouldUseIsFalse() {
        Path deleted = mock(Path.class);
        Predicate predicate = mock(Predicate.class);
        when(root.get("deleted")).thenReturn(deleted);
        when(criteriaBuilder.isFalse(deleted)).thenReturn(predicate);

        Specification<Order> specification = OrderSpecification.notDeleted();
        Predicate result = specification.toPredicate(root, query, criteriaBuilder);

        assertSame(predicate, result);
    }

    @Test
    void hasUserId_whenValueProvided_shouldUseEqual() {
        Path userId = mock(Path.class);
        Predicate predicate = mock(Predicate.class);
        when(root.get("userId")).thenReturn(userId);
        when(criteriaBuilder.equal(userId, 5L)).thenReturn(predicate);

        Specification<Order> specification = OrderSpecification.hasUserId(5L);
        Predicate result = specification.toPredicate(root, query, criteriaBuilder);

        assertSame(predicate, result);
        verify(criteriaBuilder).equal(userId, 5L);
    }

    @Test
    void hasUserId_whenNull_shouldReturnConjunction() {
        Predicate conjunction = mock(Predicate.class);
        when(criteriaBuilder.conjunction()).thenReturn(conjunction);

        Specification<Order> specification = OrderSpecification.hasUserId(null);
        Predicate result = specification.toPredicate(root, query, criteriaBuilder);

        assertSame(conjunction, result);
    }
}
