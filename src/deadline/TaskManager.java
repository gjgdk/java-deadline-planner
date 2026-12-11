package deadline;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

final class TaskManager {
    private static final Comparator<Task> BY_DUE = Comparator.comparing(Task::due)
            .thenComparing(Task::priority)
            .thenComparingInt(Task::id);
    private static final Comparator<Task> BY_PRIORITY = Comparator.comparing(Task::priority)
            .thenComparing(Task::due)
            .thenComparingInt(Task::id);

    private final TaskRepository repository;
    private List<Task> tasks;
    private long nextId;

    TaskManager(TaskRepository repository) throws IOException {
        this.repository = repository;
        tasks = new ArrayList<>(repository.load());
        nextId = 1L + tasks.stream().mapToInt(Task::id).max().orElse(0);
    }

    List<Task> list(Predicate<Task> filter, boolean prioritize) {
        return tasks.stream().filter(filter).sorted(prioritize ? BY_PRIORITY : BY_DUE).toList();
    }

    Task find(int id) {
        return tasks.stream()
                .filter(task -> task.id() == id)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("과제 번호 " + id + "을(를) 찾을 수 없습니다."));
    }

    Task add(String title, LocalDate due, Priority priority) throws IOException {
        if (nextId > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("부여할 수 있는 과제 번호를 모두 사용했습니다.");
        }
        Task task = new Task((int) nextId, title, due, priority, false);
        List<Task> updated = new ArrayList<>(tasks);
        updated.add(task);
        commit(updated);
        nextId++;
        return task;
    }

    void edit(Task task, String title, LocalDate due, Priority priority) throws IOException {
        replace(task, new Task(task.id(), title, due, priority, task.completed()));
    }

    Task toggle(Task task) throws IOException {
        Task changed = new Task(task.id(), task.title(), task.due(), task.priority(), !task.completed());
        replace(task, changed);
        return changed;
    }

    void delete(Task task) throws IOException {
        List<Task> updated = new ArrayList<>(tasks);
        updated.remove(task);
        commit(updated);
    }

    private void replace(Task task, Task changed) throws IOException {
        List<Task> updated = new ArrayList<>(tasks);
        updated.set(updated.indexOf(task), changed);
        commit(updated);
    }

    private void commit(List<Task> updated) throws IOException {
        repository.save(updated);
        tasks = updated;
    }
}
