# Reflection — Lab 7: Hash Map / Key-Value

## 1. The failure that was hardest to work through

The hardest edge case was duplicate-key rejection in `testDuplicateKey`. The red
run failed with:

```text
FAIL duplicate key: java.lang.AssertionError: first add should succeed
```

At first that looks like a trivial “the stub returns false” failure, but the
real difficulty was the invariant behind it: an ID must be unique by `equals`,
and a duplicate `add` must return `false` **without overwriting the original
record or resizing the table**. My neutral stub returned `false` for every add,
so even the first add failed. Once I implemented the map, I had to make
`putIfAbsent` check the existing chain *before* it mutated anything. If I had
inserted first and then discovered the duplicate, I would have replaced the
original record. The later assertion in the same test,

```text
duplicate add must not overwrite the original record
```

is the one that actually protects the invariant. The hard part was not the
happy path; it was making rejection a true no-op. The missing-key test also
failed at its setup add, but duplicate rejection was the one that changed how I
thought about the map’s mutation order.

## 2. Measured operations versus my complexity predictions

I used a temporary harness in `%TEMP%\opencode`, not JMH and not part of the
repository. It used `System.nanoTime()`, took the minimum of two or three runs,
and used reflection only to inspect the bucket array after the build. The timing
numbers are indicative; the chain statistics are the more stable evidence.

### Average-distribution IDs

`IDs = "S0" ... "S(n-1)"`, with load factor held at or below 0.75.

| n | add | get | snapshot | remove | capacity | load | max chain | avg non-empty chain |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1,000 | 0.33 ms | 0.17 ms | 0.41 ms | 0.18 ms | 2,048 | 0.488 | 3 | 1.52 |
| 10,000 | 1.31 ms | 0.40 ms | 0.47 ms | 0.56 ms | 16,384 | 0.610 | 5 | 1.60 |
| 100,000 | 55.36 ms | 8.75 ms | 10.74 ms | 4.52 ms | 262,144 | 0.381 | 4 | 1.14 |
| 1,000,000 | 325.69 ms | 48.80 ms | 81.02 ms | 43.55 ms | 2,097,152 | 0.477 | 6 | 1.24 |

This is what expected constant-time behavior should look like structurally: the
maximum chain stayed between 3 and 6, and the average non-empty chain stayed
between 1.14 and 1.60, even as `n` grew by 1,000×. The per-operation timings grew
roughly linearly with `n`, so the per-operation cost stayed roughly constant.
The timings are noisy because of JIT warm-up, allocation, and GC; the 100,000
add number is visibly inflated compared with the larger run. That is why I trust
the chain counts more than any single millisecond value.

### Forced same-hash collisions

All IDs were distinct strings built from `"Aa"`/`"BB"` blocks, so every ID had
the same `String.hashCode` and landed in one bucket.

| n | add | get | remove | max chain |
|---:|---:|---:|---:|---:|
| 512 | 0.57 ms | 0.37 ms | 0.17 ms | 512 |
| 1,024 | 1.87 ms | 1.85 ms | 1.16 ms | 1,024 |
| 2,048 | 7.46 ms | 8.47 ms | 3.81 ms | 2,048 |
| 4,096 | 33.44 ms | 25.48 ms | 15.08 ms | 4,096 |
| 8,192 | 139.06 ms | 116.25 ms | 70.08 ms | 8,192 |

This is the clean worst-case confirmation. Each doubling of `n` produced roughly
a 4× increase in total time, which is the quadratic total you get when each of
`n` operations costs `O(n)`. The maximum chain was exactly `n` in every run.
The prediction was `Θ(n)` per operation in the worst case, and the measurements
match that.

### Character frequency

| text length | all `'a'` | 95 printable ASCII characters cycling |
|---:|---:|---:|
| 10,000 | 2.56 ms | 2.55 ms |
| 100,000 | 5.59 ms | 2.58 ms |
| 1,000,000 | 19.92 ms | 16.21 ms |

Growing the text by 100× from 10,000 to 1,000,000 increased the time by less
than 10×, so this is clearly not quadratic for these shapes. The repeated
character case has a chain of length one; the 95-character case has short
chains. That matches my average `Θ(L)` prediction. I did not construct the
adversarial 192-character collision case here; that is handled separately
below.

## 3. The agent recommendation I checked independently

I independently verified the complexity auditor’s correction that the
character-frequency worst case is not really `O(L²)` for this implementation.
That claim mattered because it contradicted my plan, and I did not want to put a
wrong worst-case bound in the log.

I re-derived it myself. `Character.hashCode()` is the `char` value, so for a
power-of-two capacity the bucket index is just `charValue mod capacity`. With
`capacity = 2^p`, at most `65536 / capacity` distinct characters can share a
bucket. The map also guarantees at most `0.75 · capacity` entries after an
insert. So the maximum chain length is bounded by:

```text
min(0.75 · capacity, 65536 / capacity)
```

That is maximized at capacity 256, where both sides are 192. I then checked the
bound directly with a reflection probe: I inserted 192 distinct characters that
are all multiples of 256. At 192 entries the capacity was 256 and the maximum
chain was **192**. Inserting the 193rd character resized the table to 512 and
the maximum chain dropped to **97**. That is a concrete verification, not just
arithmetic. The generic `O(L²)` statement is still the right hash-map worst case
for an unbounded key domain, but it is not reachable for `Character` keys under
this capacity policy.

## 4. What I would change for much larger datasets

- Replace `String.hashCode` as the only hash with a keyed or stronger mixing
  scheme, so an adversary cannot force every ID into one bucket. The same-hash
  test above shows exactly how bad that gets: 8,192 IDs in one chain made
  lookups about 100 ms instead of microseconds.
- Treeify very long chains, the way `java.util.HashMap` does, to cap the
  collision worst case at `O(log n)` instead of `O(n)`.
- Pre-size the map from an expected record count, or use a larger initial
  capacity, to avoid repeated resize spikes and the transient `O(n + m)` copy.
- For frequent snapshots, avoid copying the whole directory every time. A
  persistent/immutable map or a documented read-only view with a copy-on-write
  policy would scale better than `new LinkedHashMap<>()` on every call.
- Use `long` for size and capacity, or at least add overflow guards, before
  claiming billion-entry support.
- For character counting, a `long[65536]` array is faster and has bounded space
  when the alphabet is known; a streaming reader would also avoid holding a huge
  text in memory. The map version is better when only a few distinct characters
  appear.
- Add real concurrency support only if it is required. Right now the directory
  is single-threaded, and a snapshot is not a synchronization barrier.
- Benchmark with JMH and separate JVM runs if these numbers ever need to be
  compared across versions. The current numbers are useful trends, not precise
  performance claims.

## 5. One remaining limitation

The committed `LabTestRunner` still does not test collisions, resize, or
snapshot encapsulation. I verified those properties with a temporary probe and
a temporary benchmark, so the implementation behavior is understood, but the
repository suite would not catch a regression in the worst-case chain handling
or in snapshot independence. The accepted audit findings are recorded in
`AGENT_LOG.md`, but they have not been implemented yet, and `src/` remains
unchanged since the audit.
