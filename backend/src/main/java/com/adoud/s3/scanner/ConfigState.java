package com.adoud.s3.scanner;

/**
 * Explicit outcome state for each individual S3 configuration API call.
 * Prevents false positives when an API fails, is denied, or is unsupported by LocalStack.
 */
public enum ConfigState {
    AVAILABLE,
    NOT_CONFIGURED,
    DISABLED_BY_OWNERSHIP,
    UNSUPPORTED,
    ACCESS_DENIED,
    ERROR
}
