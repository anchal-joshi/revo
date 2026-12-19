package com.revo.auth.event;

import com.revo.common.mail.EmailService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class VerificationEmailListener {

    private final EmailService emailService;

    public VerificationEmailListener(EmailService emailService) {
        this.emailService = emailService;
    }

    /** Runs only if the surrounding transaction committed successfully. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVerificationEmailRequested(VerificationEmailRequestedEvent event) {
        emailService.sendVerificationEmail(
                event.email(), event.fullName(), event.rawToken(), event.validForHours());
    }
}