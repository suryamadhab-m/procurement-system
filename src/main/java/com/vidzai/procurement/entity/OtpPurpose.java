package com.vidzai.procurement.entity;

/** Why a one-time code was sent. Must match chk_otp_purpose in schema.sql. */
public enum OtpPurpose {
    LOGIN,
    RESET
}