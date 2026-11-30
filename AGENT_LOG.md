# Agent Log — Lab 7: Hash Map / Key-Value (Java)

## Environment
- Date: 2026-11-30
- Workspace: .../DSA-Projects/07-hashmap-key-value
- Toolchain: javac/java 27
- Test mechanism: plain `main` runner with Java `assert`, run with `-ea`
- Version control: none (not a git repo)

## Status
Implementation complete and green: 6 passed, 0 failed. The plan was drafted in
chat because plan mode is read-only; `AGENT_LOG.md` did not exist until this
session. Audit decisions are recorded below. Accepted fixes are not yet
implemented. No `src/` or `test/` code was changed during the audit or this log
write; only `AGENT_LOG.md` was created.

## Plan summary

### Scope
A keyed student directory backed by a from-scratch separate-chaining hash map:
unique `String` IDs, duplicate rejection, retrieval, update, removal, and
immutable snapshots. A character-frequency counter reuses the same map. No
built-in map is used for the backing structure; `java.util` is used only for
the returned snapshot type.

### Files
| File | Purpose |
|---|---|
| `src/Student.java` | Immutable `id`, `name`, `grade`; validates non-null ID/name |
| `src/StudentDirectory.java` | Directory API plus private generic `ChainedMap<K,V>` and `Node<K,V>` |
| `test/LabTestRunner.java` | Assert-based runner; exit code 1 on failure |
| `AGENT_LOG.md` | Plan, audit findings, decisions, session issues, results |

### API contract
| Method | Behavior | Failure behavior |
|---|---|---|
| `boolean add(Student s)` | Insert under `s.getId()` if absent | `false` on duplicate; original untouched; `IllegalArgumentException` on null student or null/blank ID |
| `Student get(String id)` | Return stored record | `null` if missing; `IllegalArgumentException` on null/blank ID |
| `boolean update(String id, Student updated)` | Replace value for existing key | `false` if missing; `IllegalArgumentException` if null or `updated.getId()` differs |
| `boolean remove(String id)` | Remove record | `false` if missing; no mutation on miss |
| `boolean containsKey(String id)` | Membership test | `false` if missing |
| `int size()` / `boolean isEmpty()` | Entry count / emptiness | none |
| `Map<String, Student> snapshot()` | Immutable copy of all entries | empty immutable map when empty |
| `static Map<Character, Integer> characterFrequency(String text)` | Count UTF-16 `char` values | `IllegalArgumentException` on null text |

### Representation
```text
StudentDirectory
  ChainedMap<String, Student> map

ChainedMap<K,V>
  Node<K,V>[] buckets
  int size
  int capacity
  static final int INITIAL_CAPACITY = 16
  static final double LOAD_FACTOR = 0.75

Node<K,V>
  K key
  V value
  Node<K,V> next
```

Hash and indexing:
- `h = key.hashCode(); h ^= (h >>> 16);`
- `index = Math.floorMod(h, buckets.length)`
- Capacity doubles when `(size + 1) / capacity > 0.75`.
- Collisions use singly linked chains; insertion is at the bucket head.
- Duplicate detection uses `equals`, not hash alone.

### Edge cases
- Empty directory: size 0, isEmpty true, get null, update/remove false, empty snapshot.
- Duplicate key: `add` false, size unchanged, original record preserved.
- Duplicate after removal: ID can be added again.
- Missing key: get null; update/remove false; no insertion or size change.
- Record update: same ID, fields replaced, size unchanged.
- Update with mismatched ID: rejected before mutation.
- Removal at bucket-chain head, middle, and tail.
- Distinct IDs with the same hash: independent get/update/remove.
- Resize/rehash: all entries remain retrievable.
- Snapshot independence and immutability.
- Repeated characters: `"aaa"` -> `{a=3}`; `"Aa"` -> `{A=1, a=1}`.
- Empty text: empty count map.
- Null text: `IllegalArgumentException`.
- Whitespace, punctuation, digits, accented characters, and surrogate pairs.
- Null/blank IDs rejected; IDs are not trimmed.
- No bucket shrinking after mass removal.
- No thread safety; snapshots are point-in-time copies, not synchronization.

### Pseudocode
```text
add(s):
  require s != null and s.id non-null/non-empty
  return map.putIfAbsent(s.id, s)

get(id):
  require id non-null/non-empty
  return map.get(id)                 # null if missing

update(id, updated):
  require id non-null/non-empty
  require updated != null and updated.id.equals(id)
  return map.replace(id, updated) != null

remove(id):
  require id non-null/non-empty
  return map.remove(id) != null

snapshot():
  copy = new LinkedHashMap()
  for each bucket and node:
    copy.put(node.key, node.value)
  return Collections.unmodifiableMap(copy)

characterFrequency(text):
  require text != null
  counts = new ChainedMap<Character,Integer>()
  for each UTF-16 char c in text:
    previous = counts.get(c)
    counts.put(c, previous == null ? 1 : previous + 1)
  return counts.snapshot()

ChainedMap.putIfAbsent(key, value):
  require key and value non-null
  if findNode(key) != null: return false
  if (size + 1) / capacity > LOAD_FACTOR: resize()
  prepend new Node(key, value) to bucket
  size++
  return true

ChainedMap.resize():
  newCapacity = capacity * 2
  reinsert every node into new buckets using new capacity
```

### Plan complexity
| Operation | Average | Worst-case collisions | Auxiliary space |
|---|---|---|---|
| `add` | `Θ(1 + α) = Θ(1)` | `Θ(n)`; `Θ(n + m)` on resize | `Θ(1)`; `Θ(n + m)` transient |
| `get` / `update` / `remove` / `containsKey` | `Θ(1 + α) = Θ(1)` | `Θ(n)` | `Θ(1)` |
| `snapshot` | `Θ(n + m)` | `Θ(n + m)` | `Θ(n)` |
| `size` / `isEmpty` | `Θ(1)` | `Θ(1)` | `Θ(1)` |
| Total storage | — | — | `Θ(n + m)` |

`α = n/m ≤ 0.75`. Resize is amortized `Θ(1)` per insertion. `String.hashCode`
is not collision-resistant, so adversarial IDs can force `Θ(n)` operations.

Character frequency, where `L` is text length and `k` is distinct characters:
- Average: `Θ(L)` expected; space `Θ(k + m)`, output `Θ(k)`.
- Generic worst: `Θ(L · k) = O(L²)` if all distinct characters collide.
- Repeated same character: `Θ(L)` time and `Θ(1 + m)` space.

## Test-first and results

Red run with neutral stub returns:
```text
FAIL empty map: java.lang.AssertionError: new directory should be empty
FAIL duplicate key: java.lang.AssertionError: first add should succeed
FAIL missing key: java.lang.AssertionError: setup add should succeed
FAIL record update: java.lang.AssertionError: setup add should succeed
FAIL removal: java.lang.AssertionError: setup add S001 should succeed
FAIL repeated characters: java.lang.AssertionError: a should appear 3 times

Passed: 0, Failed: 6
```

Green run after implementation:
```text
PASS empty map
PASS duplicate key
PASS missing key
PASS record update
PASS removal
PASS repeated characters

Passed: 6, Failed: 0
```

## Audit findings and decisions

Decisions are recorded from this audit on your behalf and remain open to
override.

### Test coverage

| # | Finding | Decision | Reason |
|---|---|---|---|
| T1 | No snapshot encapsulation tests | Accept | I want proof the returned map is immutable and independent before I trust it. |
| T2 | No collision tests | Accept | Collisions are the point of a hash map, so same-hash IDs must be tested. |
| T3 | No resize/rehash test | Accept | The current suite never crosses 12 entries, so resize is unverified. |
| T4 | `containsKey` is never tested | Accept | It is public API, and I do not want it shipping untested. |
| T5 | Validation paths are untested | Accept | Null, blank, and mismatched-update behavior is part of the contract. |
| T6 | No re-add-after-removal test | Accept | It is cheap, and it confirms removal does not poison the ID. |
| T7 | Character semantics are only ASCII-tested | Accept | I want case, whitespace, non-ASCII, and null behavior explicit. |
| T8 | No randomized differential test | Accept | A fixed-seed comparison catches boundary bugs my hand-picked cases miss. |
| T9 | Snapshot is only tested when empty | Accept | Empty-only coverage does not prove snapshot contents or independence. |
| T10 | Duplicate-add test checks only the name | Accept | I want the original object or grade preserved, not just the name. |
| T11 | No size/isEmpty transition tests | Accept | A cheap lifecycle check across add, duplicate, and removal is worth it. |
| T12 | Runner catches `Throwable` | Reject for now | It is a lab runner, and broad catching keeps all groups reporting; the churn is not worth it. |

### Edge cases

| # | Finding | Decision | Reason |
|---|---|---|---|
| E1 | Whitespace-only IDs are accepted, but the plan said blank IDs are rejected | Accept | Whitespace-only should not be a valid key; I will reject it without trimming stored IDs. |
| E2 | `Student` is not `final` | Accept | Snapshot safety should not depend on callers not subclassing; I will make it final or defensively copy. |
| E3 | `add` calls `student.getId()` twice | Accept | It is a trivial fix and avoids inconsistent IDs from a dynamic getter. |
| E4 | Buckets do not shrink after mass removal | Reject for now | Peak memory is acceptable for this lab, and I will document it instead. |
| E5 | Snapshot order is bucket/chain order, not insertion order | Accept (document) | I will document the order as unspecified; no code change is needed. |
| E6 | Snapshot is shallow | Reject for now | Making `Student` final is enough; a deep copy adds cost without benefit. |
| E7 | Character counter uses UTF-16 code units | Accept (document) | I chose `Character` keys, so I will document that surrogate pairs count as two units. |
| E8 | Character counting is case/whitespace/punctuation-sensitive | Accept (document) | That is the intended policy, and the new tests will make it explicit. |
| E9 | `Student` has no `equals`/`hashCode` | Accept | I want value equality for snapshot comparisons and client use. |
| E10 | No thread-safety guarantee | Accept (document) | This is a single-threaded lab; a note is enough. |
| E11 | `int` size/capacity could overflow at extreme sizes | Reject for now | Lab-scale data will not reach it; I do not need `long` or guards. |
| E12 | `remove` discards the removed record | Reject for now | The boolean contract is intentional; add `removeAndGet` only if I need it later. |

### Snapshot encapsulation

| # | Finding | Decision | Reason |
|---|---|---|---|
| S1 | Snapshot is an unmodifiable copy, not the backing map | Accept (confirm) | The probe confirmed `put` and `remove` on the snapshot are rejected. |
| S2 | Snapshot is independent of later directory mutations | Accept (confirm) | The probe confirmed later add/remove does not change an earlier snapshot. |
| S3 | Shallow copy relies on `Student` immutability | Accept (tracked by E2) | I will make `Student` final so the guarantee is unconditional. |
| S4 | Snapshot iteration order is not insertion order | Accept (document) | I will document it; callers should not depend on order. |
| S5 | Snapshot is not synchronized | Accept (document) | I will document that it is not a concurrency mechanism. |

### Complexity

| # | Finding | Decision | Reason |
|---|---|---|---|
| C1 | Directory average `Θ(1 + α)`, worst `Θ(n)` per operation | Accept (confirm) | With `α ≤ 0.75`, expected operations are constant, but adversarial collisions are linear. |
| C2 | Resize is amortized `Θ(1)`, but a single resize is `Θ(n + m)` | Accept (confirm) | I want the distinction recorded so nobody calls every insert worst-case linear. |
| C3 | Snapshot is `Θ(n + m)` time and `Θ(n)` auxiliary/output space | Accept (confirm) | Encapsulation is not free; the copy costs linear time and space. |
| C4 | Plan’s `O(L²)` character-frequency worst case is too pessimistic | Accept (correct the record) | With `Character.hashCode`, power-of-two capacity, and load factor 0.75, the maximum chain length is 192, so actual worst time is `O(L)`. |
| C5 | Generic collision bound still applies if the key domain is unbounded | Accept (document) | The `O(L²)` bound is still the right generic hash-map statement, just not reachable for `Character` here. |

## Session issues, errors, and agent limitations

- **Reviewer agents unavailable:** `@test-reviewer` and `@complexity-auditor` are
  not configured in this environment (only `explore` and `general` exist). Both
  review passes were performed directly by the main agent.
- **Empty workspace:** `07-hashmap-key-value` was initially empty. The requested
  `src/StudentDirectory.java`, `src/Student.java`, `test/LabTestRunner.java`, and
  `AGENT_LOG.md` did not exist. Conventions were learned from labs 03 and 04.
- **Plan mode blocked the log:** the plan was produced in chat only because plan
  mode is read-only. `AGENT_LOG.md` remained uncreated until this session.
- **Missing log during implementation:** the implementation request referred to a
  plan in `AGENT_LOG.md`, but the file did not exist yet; the implementation was
  matched against the plan drafted in chat.
- **Red-run nuance:** the red run used neutral-default stubs, so the six groups
  failed through `AssertionError` rather than `UnsupportedOperationException`.
- **Out-of-tree probe:** a temporary `ReviewProbe.java` was compiled in
  `%TEMP%\opencode`, not in the workspace. It verified snapshot rejection and
  independence, `"Aa"`/`"BB"` collisions, 100-entry resize, null validation, and
  character-count semantics.
- **Whitespace-only ID mismatch:** the audit found that `" "` is currently
  accepted as an ID even though the plan said blank IDs are rejected. This is
  recorded as E1 and has not been fixed.
- **Console encoding in probe:** a combining accent displayed as `?` in the
  probe output, but the frequency map size (2) confirmed the code-unit behavior.
- **No API/connection errors** occurred this session.
- **No git repository** is present, so no commit or diff review was possible.
- **Accepted fixes are pending:** findings marked Accept are recorded but not
  implemented. No `src/` or `test/` code was changed during the audit or log
  write.

## Session log
| Date | Phase | Action | Result / notes |
|---|---|---|---|
| 2026-11-30 | Recon | Found empty 07 workspace; read labs 03/04 for conventions | javac/java 27; no git |
| 2026-11-30 | Plan | Drafted API, edge cases, pseudocode, complexity in chat | Plan-mode only; no file |
| 2026-11-30 | Test-first | Added six failing test groups and neutral stubs | Red: 0 passed, 6 failed |
| 2026-11-30 | Implement | Built `ChainedMap`, directory API, snapshots, character counter | Green: 6 passed, 0 failed |
| 2026-11-30 | Audit | Reviewed tests, edge cases, snapshot encapsulation, complexity; ran temp probe | 34 findings recorded |
| 2026-11-30 | Log | Created `AGENT_LOG.md`; `src/` and `test/` unchanged | Decisions open to override |

## Verification commands
```text
javac -d out src/*.java test/*.java
java -ea -cp out LabTestRunner
```

PowerShell fallback if globs do not expand:
```text
javac -d out src\Student.java src\StudentDirectory.java test\LabTestRunner.java
java -ea -cp out LabTestRunner
```
