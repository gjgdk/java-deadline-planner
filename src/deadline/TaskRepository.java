package deadline;

import java.io.IOException;
import java.util.List;

interface TaskRepository {
    List<Task> load() throws IOException;

    void save(List<Task> tasks) throws IOException;
}
