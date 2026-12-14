package com.securebank.notification;

import com.securebank.entity.Notification;
import com.securebank.entity.NotificationType;
import com.securebank.entity.RoleName;
import com.securebank.entity.User;
import com.securebank.exception.ApiException;
import com.securebank.repository.NotificationRepository;
import com.securebank.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
@Transactional
public class NotificationService {
    public record View(Long id, NotificationType type, String title, String message, boolean read, Instant at) {}
    public record Inbox(long unread, List<View> items, int page, int totalPages) {}

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, UserRepository users, Clock clock) {
        this.notifications = notifications;
        this.users = users;
        this.clock = clock;
    }

    public void send(Long userId, NotificationType type, String title, String message) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        notifications.save(n);
    }

    public int sendToRole(RoleName role, NotificationType type, String title, String message) {
        List<User> targets = users.findActiveByRole(role);
        targets.forEach(u -> send(u.getId(), type, title, message));
        return targets.size();
    }

    @Transactional(readOnly = true)
    public Inbox inbox(Long userId, int page, int size) {
        var result = notifications.findByUserIdOrderByCreatedAtDescIdDesc(userId,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100)));
        var items = result.map(n -> new View(n.getId(), n.getType(), n.getTitle(), n.getMessage(),
                n.getReadAt() != null, n.getCreatedAt())).getContent();
        return new Inbox(notifications.countByUserIdAndReadAtIsNull(userId), items,
                result.getNumber(), result.getTotalPages());
    }

    public void markRead(Long userId, Long id) {
        Notification n = notifications.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ApiException.notFound("Notification"));
        if (n.getReadAt() == null) n.setReadAt(clock.instant());
    }

    public void markAllRead(Long userId) {
        notifications.markAllRead(userId, clock.instant());
    }
}
