package com.vidzai.procurement.security;

import java.lang.annotation.*;

/** Controller parameter filled with the signed-in user's id (from the JWT). */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentUser {
}