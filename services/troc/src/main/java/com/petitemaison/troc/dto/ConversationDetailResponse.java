package com.petitemaison.troc.dto;

import java.util.List;

/** Une conversation et ses messages, du plus ancien au plus récent. */
public record ConversationDetailResponse(
        ConversationResponse conversation,
        List<MessageResponse> messages
) {
}
