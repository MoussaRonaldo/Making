package com.studyhub.model;

/**
 * An assessment (quiz, test or exam). Shares storage with {@link Assignment} but is surfaced
 * separately on the dashboard and calendar ("Upcoming tests") and colour-coded differently.
 */
public class Test extends Assignment {
    public Test() {
        setType(AssignmentType.TEST);
    }

    @Override
    public EntryKind getEntryKind() { return EntryKind.TEST; }
}
