package com.securebank.service;

import com.securebank.audit.AuditService;
import com.securebank.dto.BankingDtos.AddBeneficiary;
import com.securebank.entity.*;
import com.securebank.exception.AccountNotFoundException;
import com.securebank.exception.InvalidTransactionException;
import com.securebank.notification.NotificationService;
import com.securebank.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BeneficiaryServiceTest {
    @Mock BeneficiaryRepository beneficiaries;
    @Mock BankAccountRepository accounts;
    @Mock UserRepository users;
    @Mock PasswordEncoder encoder;
    @Mock NotificationService notifications;
    @Mock AuditService audit;
    @Mock Clock clock;
    @InjectMocks BeneficiaryService service;

    @Test
    void holderNameMustMatch() {
        BankAccount account = new BankAccount();
        account.setUserId(2L);
        User owner = new User();
        owner.setFullName("Priya Patil");
        when(accounts.findByAccountNumber("501000000003")).thenReturn(Optional.of(account));
        when(users.findById(2L)).thenReturn(Optional.of(owner));

        assertThrows(AccountNotFoundException.class,
                () -> service.add(1L, new AddBeneficiary("501000000003", "Someone Else", "x")));
        verify(beneficiaries, never()).save(any());
    }

    @Test
    void verificationNeedsTheRightPassword() {
        User user = new User();
        user.setPasswordHash("hash");
        when(beneficiaries.findByIdAndUserId(4L, 1L)).thenReturn(Optional.of(new Beneficiary()));
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(encoder.matches("bad", "hash")).thenReturn(false);

        assertThrows(InvalidTransactionException.class, () -> service.verify(1L, 4L, "bad"));
    }
}
