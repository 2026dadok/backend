package dongsim.dadok.ai.service;

import dongsim.dadok.ai.domain.dto.AiMessage;
import dongsim.dadok.library.shared.domain.dto.AiReflectionRequest;
import dongsim.dadok.library.shared.domain.dto.AiReflectionResponse;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

@Service
public class AiSharedReflectionIdempotencyStore {

    private static final Duration COMPLETED_TTL = Duration.ofMinutes(10);

    private final ConcurrentHashMap<String, CachedResponse> completedResponses = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CompletableFuture<AiReflectionResponse>> inFlight =
            new ConcurrentHashMap<>();
    private final AtomicLong lastCleanupAt = new AtomicLong();

    public AiReflectionResponse execute(
            String userId,
            Long sharedReadingId,
            String idempotencyKey,
            AiReflectionRequest request,
            Supplier<AiReflectionResponse> action
    ) {
        cleanupExpiredResponses();
        String cacheKey = buildCacheKey(userId, sharedReadingId, idempotencyKey, request);
        CachedResponse cached = completedResponses.get(cacheKey);
        if (cached != null) {
            if (!cached.isExpired(System.currentTimeMillis())) {
                return cached.response();
            }
            completedResponses.remove(cacheKey, cached);
        }

        CompletableFuture<AiReflectionResponse> newFuture = new CompletableFuture<>();
        CompletableFuture<AiReflectionResponse> existing = inFlight.putIfAbsent(cacheKey, newFuture);
        if (existing != null) {
            return await(existing);
        }

        try {
            AiReflectionResponse response = action.get();
            completedResponses.put(cacheKey, new CachedResponse(response));
            newFuture.complete(response);
            return response;
        } catch (RuntimeException e) {
            newFuture.completeExceptionally(e);
            throw e;
        } finally {
            inFlight.remove(cacheKey, newFuture);
        }
    }

    private void cleanupExpiredResponses() {
        long now = System.currentTimeMillis();
        long previous = lastCleanupAt.get();
        if (now - previous < 60_000L || !lastCleanupAt.compareAndSet(previous, now)) {
            return;
        }
        completedResponses.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
    }

    private AiReflectionResponse await(CompletableFuture<AiReflectionResponse> future) {
        try {
            return future.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw e;
        }
    }

    private String buildCacheKey(
            String userId,
            Long sharedReadingId,
            String idempotencyKey,
            AiReflectionRequest request
    ) {
        String prefix = "user:" + userId + ":shared:" + sharedReadingId + ":";
        if (StringUtils.hasText(idempotencyKey)) {
            return prefix + "header:" + idempotencyKey.trim();
        }
        return prefix + "fingerprint:" + fingerprint(request);
    }

    private String fingerprint(AiReflectionRequest request) {
        StringBuilder raw = new StringBuilder()
                .append(request.bookTitle()).append('\n')
                .append(request.author()).append('\n');
        for (AiMessage message : request.messages()) {
            raw.append(message.role()).append('\n')
                    .append(message.content()).append('\n');
        }

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(raw.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Idempotency fingerprint를 생성할 수 없습니다.", e);
        }
    }

    private record CachedResponse(
            AiReflectionResponse response,
            long expiresAt
    ) {
        private CachedResponse(AiReflectionResponse response) {
            this(response, System.currentTimeMillis() + COMPLETED_TTL.toMillis());
        }

        private boolean isExpired(long now) {
            return now >= expiresAt;
        }
    }
}
