import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class StudentDirectory {

    private static final int INITIAL_CAPACITY = 16;
    private static final double LOAD_FACTOR = 0.75;

    private final ChainedMap<String, Student> map;

    public StudentDirectory() {
        this.map = new ChainedMap<>(INITIAL_CAPACITY, LOAD_FACTOR);
    }

    public boolean add(Student student) {
        if (student == null) {
            throw new IllegalArgumentException("student must be non-null");
        }
        validateId(student.getId());
        return map.putIfAbsent(student.getId(), student);
    }

    public Student get(String id) {
        validateId(id);
        return map.get(id);
    }

    public boolean update(String id, Student updated) {
        validateId(id);
        if (updated == null) {
            throw new IllegalArgumentException("updated student must be non-null");
        }
        if (!id.equals(updated.getId())) {
            throw new IllegalArgumentException("updated student ID must match the key");
        }
        return map.replace(id, updated) != null;
    }

    public boolean remove(String id) {
        validateId(id);
        return map.remove(id) != null;
    }

    public boolean containsKey(String id) {
        validateId(id);
        return map.containsKey(id);
    }

    public int size() {
        return map.size();
    }

    public boolean isEmpty() {
        return map.isEmpty();
    }

    public Map<String, Student> snapshot() {
        return map.snapshot();
    }

    public static Map<Character, Integer> characterFrequency(String text) {
        if (text == null) {
            throw new IllegalArgumentException("text must be non-null");
        }
        ChainedMap<Character, Integer> counts = new ChainedMap<>(INITIAL_CAPACITY, LOAD_FACTOR);
        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            Integer previous = counts.get(current);
            counts.put(current, previous == null ? 1 : previous + 1);
        }
        return counts.snapshot();
    }

    private static void validateId(String id) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("id must be non-null and non-empty");
        }
    }

    private static final class ChainedMap<K, V> {

        private Node<K, V>[] buckets;
        private int size;
        private final double loadFactor;

        @SuppressWarnings("unchecked")
        ChainedMap(int initialCapacity, double loadFactor) {
            if (initialCapacity <= 0) {
                throw new IllegalArgumentException("initialCapacity must be positive");
            }
            if (loadFactor <= 0.0 || loadFactor >= 1.0) {
                throw new IllegalArgumentException("loadFactor must be between 0 and 1");
            }
            this.buckets = (Node<K, V>[]) new Node<?, ?>[initialCapacity];
            this.loadFactor = loadFactor;
        }

        int size() {
            return size;
        }

        boolean isEmpty() {
            return size == 0;
        }

        boolean putIfAbsent(K key, V value) {
            validateEntry(key, value);
            if (findNode(key) != null) {
                return false;
            }
            if (needsResize()) {
                resize();
            }
            int index = indexFor(key, buckets.length);
            buckets[index] = new Node<>(key, value, buckets[index]);
            size++;
            return true;
        }

        void put(K key, V value) {
            validateEntry(key, value);
            Node<K, V> existing = findNode(key);
            if (existing != null) {
                existing.value = value;
                return;
            }
            if (needsResize()) {
                resize();
            }
            int index = indexFor(key, buckets.length);
            buckets[index] = new Node<>(key, value, buckets[index]);
            size++;
        }

        V get(K key) {
            Node<K, V> node = findNode(key);
            return node == null ? null : node.value;
        }

        boolean containsKey(K key) {
            return findNode(key) != null;
        }

        V replace(K key, V value) {
            validateEntry(key, value);
            Node<K, V> node = findNode(key);
            if (node == null) {
                return null;
            }
            V previous = node.value;
            node.value = value;
            return previous;
        }

        V remove(K key) {
            validateKey(key);
            int index = indexFor(key, buckets.length);
            Node<K, V> previous = null;
            Node<K, V> current = buckets[index];
            while (current != null) {
                if (current.key.equals(key)) {
                    if (previous == null) {
                        buckets[index] = current.next;
                    } else {
                        previous.next = current.next;
                    }
                    size--;
                    return current.value;
                }
                previous = current;
                current = current.next;
            }
            return null;
        }

        Map<K, V> snapshot() {
            Map<K, V> copy = new LinkedHashMap<>();
            for (Node<K, V> head : buckets) {
                Node<K, V> current = head;
                while (current != null) {
                    copy.put(current.key, current.value);
                    current = current.next;
                }
            }
            return Collections.unmodifiableMap(copy);
        }

        private Node<K, V> findNode(K key) {
            validateKey(key);
            int index = indexFor(key, buckets.length);
            Node<K, V> current = buckets[index];
            while (current != null) {
                if (current.key.equals(key)) {
                    return current;
                }
                current = current.next;
            }
            return null;
        }

        private boolean needsResize() {
            return (size + 1.0) / buckets.length > loadFactor;
        }

        @SuppressWarnings("unchecked")
        private void resize() {
            Node<K, V>[] oldBuckets = buckets;
            int newCapacity = oldBuckets.length * 2;
            Node<K, V>[] newBuckets = (Node<K, V>[]) new Node<?, ?>[newCapacity];
            for (Node<K, V> head : oldBuckets) {
                Node<K, V> current = head;
                while (current != null) {
                    Node<K, V> next = current.next;
                    int index = indexFor(current.key, newCapacity);
                    current.next = newBuckets[index];
                    newBuckets[index] = current;
                    current = next;
                }
            }
            buckets = newBuckets;
        }

        private static int indexFor(Object key, int capacity) {
            int hash = key.hashCode();
            hash ^= hash >>> 16;
            return Math.floorMod(hash, capacity);
        }

        private static <K, V> void validateEntry(K key, V value) {
            validateKey(key);
            if (value == null) {
                throw new IllegalArgumentException("value must be non-null");
            }
        }

        private static void validateKey(Object key) {
            if (key == null) {
                throw new IllegalArgumentException("key must be non-null");
            }
        }
    }

    private static final class Node<K, V> {

        private final K key;
        private V value;
        private Node<K, V> next;

        Node(K key, V value, Node<K, V> next) {
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }
}
