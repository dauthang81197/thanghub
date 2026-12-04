package com.thanghub.expense;

import java.time.LocalDate;
import java.util.List;

/** Reads a message or a bill and says which entries it describes. It records nothing itself. */
interface AssistantModel {
    record Picture(String mediaType, byte[] bytes) {}

    record Request(String text, Picture picture, LocalDate today, List<String> categories) {}

    /** Every value is untrusted text until {@link ExpenseService} has checked it. */
    record Proposal(String kind, String amount, String date, String category, String note) {}

    record Answer(String reply, List<Proposal> entries) {}

    /** The model could not give a usable answer; the message is safe to show. */
    class Unavailable extends RuntimeException {
        Unavailable(String message) {
            super(message);
        }
    }

    boolean configured();

    Answer read(Request request);
}
