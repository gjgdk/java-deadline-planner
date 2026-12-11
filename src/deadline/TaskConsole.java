package deadline;

import java.io.Console;
import java.io.EOFException;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.List;
import java.util.Scanner;
import java.util.function.Predicate;

public final class TaskConsole {
    private final Scanner input;
    private final PrintWriter out;
    private final TaskManager manager;

    private TaskConsole(Scanner input, PrintWriter out, TaskManager manager) {
        this.input = input;
        this.out = out;
        this.manager = manager;
    }

    public static void main(String[] args) {
        Console terminal = System.console();
        PrintWriter out = terminal == null
                ? new PrintWriter(System.out, true, StandardCharsets.UTF_8) : terminal.writer();

        if (args.length > 1) {
            out.println("사용법: java -cp out deadline.TaskConsole [데이터 파일]");
            System.exit(2);
        }

        try {
            Path file = Path.of(args.length == 1 ? args[0] : "data/tasks.tsv").toAbsolutePath().normalize();
            if (file.getFileName() == null) {
                throw new IOException("저장할 파일 이름을 지정하세요.");
            }
            Files.createDirectories(file.getParent());
            Path lockFile = file.resolveSibling(file.getFileName() + ".lock");

            try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 FileLock lock = channel.tryLock()) {
                if (lock == null) {
                    throw new IOException("다른 실행 창에서 같은 데이터 파일을 사용 중입니다.");
                }
                TaskManager manager = new TaskManager(new TsvTaskRepository(file));
                Scanner input = terminal == null
                        ? new Scanner(System.in, StandardCharsets.UTF_8) : new Scanner(terminal.reader());
                new TaskConsole(input, out, manager).run();
            }
        } catch (IOException | InvalidPathException failure) {
            out.println("시작 오류: " + failure.getMessage());
            System.exit(1);
        }
    }

    private void run() {
        out.println("=== 과제 마감 관리 ===");
        try {
            while (true) {
                out.println();
                out.println("1 등록  2 조회  3 수정  4 완료/되돌리기  5 삭제  0 종료");
                try {
                    switch (read("메뉴").strip()) {
                        case "1" -> add();
                        case "2" -> list();
                        case "3" -> edit();
                        case "4" -> toggle();
                        case "5" -> delete();
                        case "0" -> {
                            return;
                        }
                        default -> out.println("메뉴 번호 0~5 중에서 선택하세요.");
                    }
                } catch (IllegalArgumentException invalid) {
                    out.println("입력 오류: " + invalid.getMessage());
                } catch (EOFException ended) {
                    return;
                } catch (IOException failure) {
                    out.println("저장 오류: 변경을 적용하지 못했습니다. " + failure.getMessage());
                }
            }
        } finally {
            out.println("프로그램을 종료합니다.");
        }
    }

    private void add() throws IOException {
        String title = title("제목", null);
        LocalDate due = date(null);
        Priority priority = priority(null);
        Task task = manager.add(title, due, priority);
        out.printf("등록 완료 #%d %s%n", task.id(), task.title());
    }

    private void list() throws EOFException {
        Predicate<Task> filter = switch (read("상태 (1 전체 / 2 진행 중·마감 지남 / 3 완료)").strip()) {
            case "1" -> task -> true;
            case "2" -> task -> !task.completed();
            case "3" -> Task::completed;
            default -> throw new IllegalArgumentException("상태는 1~3 중에서 선택하세요.");
        };
        boolean prioritize = switch (read("정렬 (1 마감일 / 2 우선순위)").strip()) {
            case "1" -> false;
            case "2" -> true;
            default -> throw new IllegalArgumentException("정렬은 1~2 중에서 선택하세요.");
        };
        List<Task> tasks = manager.list(filter, prioritize);
        if (tasks.isEmpty()) {
            out.println("표시할 과제가 없습니다.");
            return;
        }
        LocalDate today = LocalDate.now();
        out.printf("%n=== 과제 목록 (%d건) ===%n", tasks.size());
        for (Task task : tasks) {
            out.printf("#%d  %s  [%s / %s]  %s%n",
                    task.id(), task.due(), task.priority().label(), task.status(today), task.title());
        }
    }

    private void edit() throws IOException {
        Task task = selectedTask();
        out.println("유지할 항목은 엔터를 누르세요.");
        String title = title("제목 (" + task.title() + ")", task.title());
        LocalDate due = date(task.due());
        Priority priority = priority(task.priority());
        manager.edit(task, title, due, priority);
        out.println("수정 완료 #" + task.id());
    }

    private void toggle() throws IOException {
        Task task = manager.toggle(selectedTask());
        out.println("상태 변경 #" + task.id() + " " + task.status(LocalDate.now()));
    }

    private void delete() throws IOException {
        Task task = selectedTask();
        String confirmation = read("삭제할 과제 #" + task.id() + " " + task.title() + " (y/N)").strip();
        if (confirmation.equalsIgnoreCase("y")) {
            manager.delete(task);
            out.println("삭제 완료 #" + task.id());
        } else {
            out.println("삭제를 취소했습니다.");
        }
    }

    private Task selectedTask() throws EOFException {
        String answer = read("과제 번호").strip();
        int id;
        try {
            id = Integer.parseInt(answer);
            if (id > 0) {
                return manager.find(id);
            }
        } catch (NumberFormatException invalid) {
            // The same guidance applies to nonnumeric and out-of-range identifiers.
        }
        throw new IllegalArgumentException("과제 번호는 양의 정수로 입력하세요.");
    }

    private String title(String label, String current) throws EOFException {
        String answer = read(label);
        return current != null && answer.isBlank() ? current : Task.validateTitle(answer);
    }

    private LocalDate date(LocalDate current) throws EOFException {
        String label = current == null ? "마감일 (YYYY-MM-DD)" : "마감일 (" + current + ")";
        String answer = read(label).strip();
        return current != null && answer.isEmpty() ? current : Task.parseDueDate(answer);
    }

    private Priority priority(Priority current) throws EOFException {
        String label = "우선순위 (1 높음 / 2 보통 / 3 낮음)";
        if (current != null) {
            label += " [" + current.label() + "]";
        }
        String answer = read(label).strip();
        if (current != null && answer.isEmpty()) {
            return current;
        }
        return switch (answer) {
            case "1" -> Priority.HIGH;
            case "2" -> Priority.NORMAL;
            case "3" -> Priority.LOW;
            default -> throw new IllegalArgumentException("우선순위는 1~3 중에서 선택하세요.");
        };
    }

    private String read(String label) throws EOFException {
        out.print(label + " > ");
        out.flush();
        if (!input.hasNextLine()) {
            throw new EOFException();
        }
        return input.nextLine();
    }
}
