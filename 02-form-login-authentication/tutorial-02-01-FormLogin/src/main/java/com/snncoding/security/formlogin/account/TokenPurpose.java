package com.snncoding.security.formlogin.account;

/** What a one-time token may be used for. A verification token cannot reset a password, and the reverse. */
public enum TokenPurpose {
    /** 02.11: proves that the user can read mails sent to the address they registered with. */
    VERIFY_EMAIL,
    /** 02.10: lets the user choose a new password. */
    RESET_PASSWORD
}
