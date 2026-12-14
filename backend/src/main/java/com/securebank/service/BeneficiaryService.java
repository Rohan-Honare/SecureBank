package com.securebank.service;

import com.securebank.audit.AuditService;
import com.securebank.dto.BankingDtos.*;
import com.securebank.entity.*;
import com.securebank.exception.*;
import com.securebank.notification.NotificationService;
import com.securebank.repository.*;
import com.securebank.util.References;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class BeneficiaryService {
    private final BeneficiaryRepository beneficiaries;
    private final BankAccountRepository accounts;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Clock clock;

    public BeneficiaryService(BeneficiaryRepository beneficiaries, BankAccountRepository accounts,
                              UserRepository users, PasswordEncoder encoder,
                              NotificationService notifications, AuditService audit, Clock clock) {
        this.beneficiaries = beneficiaries;
        this.accounts = accounts;
        this.users = users;
        this.encoder = encoder;
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryView> list(Long userId) {
        return beneficiaries.findByUserIdAndStatusNotOrderByNickname(userId, BeneficiaryStatus.REMOVED)
                .stream().map(this::view).toList();
    }

    public BeneficiaryView add(Long userId, AddBeneficiary request) {
        // One message for "no such account" and "wrong name", so account numbers cannot be probed.
        String mismatch = "No active account matches that number and holder name";
        BankAccount account = accounts.findByAccountNumber(request.accountNumber())
                .filter(a -> a.getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new AccountNotFoundException(mismatch));
        String holder = users.findById(account.getUserId()).orElseThrow().getFullName();
        if (!holder.equalsIgnoreCase(request.holderName().trim())) throw new AccountNotFoundException(mismatch);

        Beneficiary b = beneficiaries.findByUserIdAndAccountId(userId, account.getId()).orElse(null);
        if (b != null && b.getStatus() != BeneficiaryStatus.REMOVED) {
            throw ApiException.conflict("This beneficiary already exists");
        }
        if (b == null) {
            b = new Beneficiary();
            b.setUserId(userId);
            b.setAccountId(account.getId());
        }
        b.setHolderName(holder);
        b.setNickname(request.nickname().trim());
        b.setStatus(BeneficiaryStatus.PENDING_VERIFICATION);
        b.setVerifiedAt(null);
        beneficiaries.save(b);
        notifications.send(userId, NotificationType.BENEFICIARY_ADDED, "Beneficiary added",
                holder + " was added. Verify it before sending money.");
        audit.record(userId, "BENEFICIARY_ADDED", "BENEFICIARY", b.getId(), Map.of());
        return view(b);
    }

    public BeneficiaryView rename(Long userId, Long id, String nickname) {
        Beneficiary b = get(userId, id);
        b.setNickname(nickname.trim());
        return view(b);
    }

    public BeneficiaryView verify(Long userId, Long id, String password) {
        Beneficiary b = get(userId, id);
        User user = users.findById(userId).orElseThrow();
        if (!encoder.matches(password, user.getPasswordHash())) {
            throw new InvalidTransactionException("Password is incorrect");
        }
        if (b.getStatus() != BeneficiaryStatus.VERIFIED) {
            b.setStatus(BeneficiaryStatus.VERIFIED);
            b.setVerifiedAt(clock.instant());
            audit.record(userId, "BENEFICIARY_VERIFIED", "BENEFICIARY", id, Map.of());
        }
        return view(b);
    }

    public void remove(Long userId, Long id) {
        get(userId, id).setStatus(BeneficiaryStatus.REMOVED);
        audit.record(userId, "BENEFICIARY_REMOVED", "BENEFICIARY", id, Map.of());
    }

    private Beneficiary get(Long userId, Long id) {
        return beneficiaries.findByIdAndUserId(id, userId)
                .filter(b -> b.getStatus() != BeneficiaryStatus.REMOVED)
                .orElseThrow(() -> ApiException.notFound("Beneficiary"));
    }

    private BeneficiaryView view(Beneficiary b) {
        String number = accounts.findById(b.getAccountId()).orElseThrow().getAccountNumber();
        boolean recent = b.getVerifiedAt() == null
                || b.getVerifiedAt().isAfter(clock.instant().minus(Duration.ofHours(24)));
        return new BeneficiaryView(b.getId(), b.getNickname(), b.getHolderName(), References.maskAccount(number),
                b.getStatus(), recent, b.getCreatedAt());
    }
}
