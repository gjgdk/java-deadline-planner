package deadline;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class TsvTaskRepository implements TaskRepository {
    private static final String HEADER = "id\tdue\tpriority\tcompleted\ttitle";
    private final Path file;

    TsvTaskRepository(Path file) {
        this.file = file;
    }

    @Override
    public List<Task> load() throws IOException {
        BufferedReader reader;
        try {
            reader = Files.newBufferedReader(file);
        } catch (NoSuchFileException absent) {
            return List.of();
        }

        List<Task> tasks = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        try (reader) {
            if (!HEADER.equals(reader.readLine())) {
                throw new IOException("TSV 헤더가 올바르지 않습니다.");
            }

            String line;
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                try {
                    Task task = parse(line);
                    if (!ids.add(task.id())) {
                        throw new IllegalArgumentException("과제 번호가 중복됩니다.");
                    }
                    tasks.add(task);
                } catch (IllegalArgumentException invalid) {
                    throw new IOException(lineNumber + "행의 과제를 읽을 수 없습니다.", invalid);
                }
            }
        }
        return tasks;
    }

    private Task parse(String line) {
        String[] values = line.split("\t", -1);
        if (values.length != 5) {
            throw new IllegalArgumentException("열이 5개여야 합니다.");
        }
        boolean completed = switch (values[3]) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException("완료 여부가 올바르지 않습니다.");
        };
        return new Task(Integer.parseInt(values[0]), values[4], Task.parseDueDate(values[1]),
                Priority.valueOf(values[2]), completed);
    }

    @Override
    public void save(List<Task> tasks) throws IOException {
        Path staged = Files.createTempFile(file.getParent(), ".deadline-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(staged)) {
                writer.write(HEADER);
                writer.newLine();
                for (Task task : tasks) {
                    writer.write(String.join("\t", Integer.toString(task.id()), task.due().toString(),
                            task.priority().name(), Boolean.toString(task.completed()), task.title()));
                    writer.newLine();
                }
            }

            try {
                Files.move(staged, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unavailable) {
                Files.move(staged, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(staged);
        }
    }
}
