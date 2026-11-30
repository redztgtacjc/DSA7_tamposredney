public class Student {

    private final String id;
    private final String name;
    private final int grade;

    public Student(String id, String name, int grade) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("id must be non-null and non-empty");
        }
        if (name == null) {
            throw new IllegalArgumentException("name must be non-null");
        }
        this.id = id;
        this.name = name;
        this.grade = grade;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getGrade() {
        return grade;
    }

    @Override
    public String toString() {
        return id + ":" + name + ":" + grade;
    }
}
