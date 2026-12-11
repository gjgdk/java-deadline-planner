package deadline;

enum Priority {
    HIGH("높음"),
    NORMAL("보통"),
    LOW("낮음");

    private final String label;

    Priority(String label) {
        this.label = label;
    }

    String label() {
        return label;
    }
}
