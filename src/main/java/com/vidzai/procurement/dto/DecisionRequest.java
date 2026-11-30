package com.vidzai.procurement.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Body of approve / reject / return:  { "comments": "Budget looks fine" }
 * Comments are optional to approve and required to reject or return
 * (that rule is checked in ApprovalEngineService -> 400 if missing).
 */
@Getter
@Setter
@NoArgsConstructor
public class DecisionRequest {

    @Size(max = 500, message = "Comments can be at most 500 characters")
    private String comments;
}