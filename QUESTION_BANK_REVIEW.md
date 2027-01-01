# Bhidu Question Bank Review

All questions across all 5 domains plus shared Behavioural and HR rounds.

## Summary

| Domain | Topics | Questions | Common |
| --- | ---: | ---: | ---: |
| Java Backend | 21 | 128 | 6 |
| Frontend | 12 | 72 | 5 |
| Python | 12 | 72 | 5 |
| Data Analyst | 11 | 66 | 5 |
| AI/ML | 11 | 66 | 5 |
| **Total (domains)** | | **404** | **26** |

## Java Backend (`java-backend.json`)

### Core Java (3 easy / 2 medium / 2 hard)

- `jb-core-1` (`easy`) What is the difference between String, StringBuilder, and StringBuffer in Java?
- `jb-core-2` (`easy`) What is the difference between == and the equals() method in Java?
- `jb-core-5` (`easy`) **[common]** Why are Strings immutable?
- `jb-core-3` (`medium`) Why should you override both equals() and hashCode() together?
- `jb-core-6` (`medium`) What is the difference between final, finally, and finalize in Java?
- `jb-core-4` (`hard`) How would you design a truly immutable class in Java when it holds mutable fields?
- `jb-core-7` (`hard`) How does Java pass-by-value behave with object references, and when does string interning help or hurt memory?

### OOP (2 easy / 2 medium / 2 hard)

- `jb-oop-1` (`easy`) **[common]** What is the difference between an abstract class and an interface in Java?
- `jb-oop-2` (`easy`) What is the difference between method overloading and method overriding?
- `jb-oop-3` (`medium`) When should you prefer composition over inheritance in your design?
- `jb-oop-5` (`medium`) How do default and static methods in Java interfaces work, and how do you resolve diamond conflicts?
- `jb-oop-4` (`hard`) Explain SOLID principles and how one of them helped you refactor real code.
- `jb-oop-6` (`hard`) How do you apply the Liskov Substitution Principle safely when designing class hierarchies in a backend service?

### Collections (2 easy / 2 medium / 2 hard)

- `jb-col-1` (`easy`) What is the difference between ArrayList and LinkedList, and when do you pick each?
- `jb-col-5` (`easy`) What is the difference between HashSet and TreeSet in Java?
- `jb-col-2` (`medium`) **[common]** How does HashMap work internally in Java, including collision handling?
- `jb-col-3` (`medium`) What is the difference between Comparable and Comparator?
- `jb-col-4` (`hard`) How does ConcurrentHashMap achieve thread safety better than a synchronized Map?
- `jb-col-6` (`hard`) What is the difference between fail-fast and fail-safe iterators, and why does mutating a HashMap key break lookups?

### Exceptions (2 easy / 2 medium / 2 hard)

- `jb-exc-1` (`easy`) What is the difference between checked and unchecked exceptions in Java?
- `jb-exc-2` (`easy`) How does try-with-resources work, and what interface must a resource implement?
- `jb-exc-3` (`medium`) When would you create a custom exception, and what details should it carry?
- `jb-exc-5` (`medium`) What happens if both the try block and the finally block throw an exception, and how does try-with-resources handle suppressed exceptions?
- `jb-exc-4` (`hard`) How do you avoid swallowing exceptions or leaking stack traces in production APIs?
- `jb-exc-6` (`hard`) What is the performance cost of creating exceptions, and when should you avoid using exceptions for normal control flow?

### Multithreading (2 easy / 2 medium / 2 hard)

- `jb-thr-1` (`easy`) What is the difference between a thread and a process?
- `jb-thr-5` (`easy`) What is the difference between Runnable and Callable in Java?
- `jb-thr-2` (`medium`) What does the volatile keyword guarantee, and when is it not enough?
- `jb-thr-3` (`medium`) Why do we use ExecutorService instead of creating raw Thread objects?
- `jb-thr-4` (`hard`) How do you detect and prevent deadlocks in a concurrent Java service?
- `jb-thr-6` (`hard`) How do CompletableFuture pipelines and Java 21 virtual threads change how you handle I/O-heavy backend workloads?

### Java 8+ (2 easy / 2 medium / 2 hard)

- `jb-j8-1` (`easy`) What is the difference between map() and flatMap() in Java Streams?
- `jb-j8-5` (`easy`) What is a functional interface, and give two built-in examples from java.util.function?
- `jb-j8-2` (`medium`) How do you use Optional properly, and what common mistakes should you avoid?
- `jb-j8-3` (`medium`) When are Java records a good fit, and what are their limitations?
- `jb-j8-4` (`hard`) When can a parallel stream actually hurt performance in a backend application?
- `jb-j8-6` (`hard`) How do sealed classes and pattern matching for switch help model strict domain states safely?

### JVM (2 easy / 2 medium / 2 hard)

- `jb-jvm-1` (`easy`) What is the difference between JDK, JRE, and JVM?
- `jb-jvm-5` (`easy`) What happens to Java source code from javac compilation to bytecode execution on the JVM?
- `jb-jvm-2` (`medium`) What is stored in heap memory versus stack memory in the JVM?
- `jb-jvm-3` (`medium`) How does garbage collection decide which objects can be reclaimed?
- `jb-jvm-4` (`hard`) How would you investigate an OutOfMemoryError in a running Java service?
- `jb-jvm-6` (`hard`) How do G1GC and ZGC differ, and which JVM flags would you check for high GC pause times?

### JDBC (2 easy / 2 medium / 2 hard)

- `jb-jdbc-1` (`easy`) Why should you use PreparedStatement instead of Statement in JDBC?
- `jb-jdbc-5` (`easy`) Why must you close Connection, Statement, and ResultSet objects after executing a JDBC query?
- `jb-jdbc-2` (`medium`) How do you handle transactions manually using JDBC Connection?
- `jb-jdbc-3` (`medium`) What problem does a connection pool like HikariCP solve?
- `jb-jdbc-4` (`hard`) How would you batch insert a large dataset efficiently using JDBC?
- `jb-jdbc-6` (`hard`) How do you size a HikariCP connection pool and diagnose connection leak warnings under traffic spikes?

### SQL/MySQL (2 easy / 2 medium / 2 hard)

- `jb-sql-1` (`easy`) What is the difference between INNER JOIN and LEFT JOIN?
- `jb-sql-5` (`easy`) What is the difference between a primary key, a unique key, and a foreign key?
- `jb-sql-2` (`medium`) How do database indexes speed up reads, and what trade-offs do they have?
- `jb-sql-3` (`medium`) What are the ACID properties of a database transaction?
- `jb-sql-4` (`hard`) How would you debug and optimize a slow SQL query in MySQL?
- `jb-sql-6` (`hard`) How do transaction isolation levels in MySQL InnoDB prevent or allow dirty reads, non-repeatable reads, and phantom reads?

### Spring Core (2 easy / 2 medium / 2 hard)

- `jb-sc-1` (`easy`) **[common]** What is Inversion of Control and Dependency Injection in Spring?
- `jb-sc-2` (`easy`) Why is constructor injection preferred over field injection?
- `jb-sc-3` (`medium`) What are the main Spring bean scopes, and which one is the default?
- `jb-sc-5` (`medium`) Explain the main stages of the Spring bean lifecycle from instantiation to destruction.
- `jb-sc-4` (`hard`) How does Spring AOP work under the hood, and what is a self-invocation pitfall?
- `jb-sc-6` (`hard`) Why do circular dependencies happen in Spring constructor injection, and how should you fix the design cleanly?

### Spring Boot (2 easy / 2 medium / 2 hard)

- `jb-sb-1` (`easy`) What does the @SpringBootApplication annotation combine?
- `jb-sb-5` (`easy`) How do Spring Boot starters simplify dependency management compared to plain Spring?
- `jb-sb-2` (`medium`) How does Spring Boot auto-configuration decide which beans to create?
- `jb-sb-3` (`medium`) How do Spring profiles help manage dev, test, and production configs?
- `jb-sb-4` (`hard`) How do you diagnose slow startup or conflicting auto-configurations in Spring Boot?
- `jb-sb-6` (`hard`) How do you expose safe Actuator health, readiness, and liveness probes in production without leaking internal details?

### Spring MVC (2 easy / 2 medium / 2 hard)

- `jb-mvc-1` (`easy`) What is the difference between @Controller and @RestController?
- `jb-mvc-5` (`easy`) What is the difference between @RequestParam, @PathVariable, and @RequestBody?
- `jb-mvc-2` (`medium`) Walk through the lifecycle of an HTTP request in Spring MVC's DispatcherServlet.
- `jb-mvc-3` (`medium`) How do @RestControllerAdvice and @ExceptionHandler centralize error handling?
- `jb-mvc-4` (`hard`) What is the difference between a Servlet Filter and a Spring HandlerInterceptor?
- `jb-mvc-6` (`hard`) How do content negotiation and custom HttpMessageConverters handle JSON, binary, or streaming responses safely?

### Spring Data JPA (2 easy / 3 medium / 2 hard)

- `jb-jpa-1` (`easy`) What is the difference between CrudRepository and JpaRepository?
- `jb-jpa-6` (`easy`) What is the difference between save() and saveAndFlush() in Spring Data JPA?
- `jb-jpa-2` (`medium`) How do derived query methods differ from custom @Query JPQL queries?
- `jb-jpa-3` (`medium`) How do you implement pagination and sorting cleanly with Pageable?
- `jb-jpa-5` (`medium`) **[common]** What does @Transactional do, and when might it fail to roll back?
- `jb-jpa-4` (`hard`) How does @Transactional propagation work, and why should you avoid holding transactions open during HTTP calls?
- `jb-jpa-7` (`hard`) When should you use DTO projections or native queries instead of loading full managed JPA entities?

### Hibernate (2 easy / 2 medium / 2 hard)

- `jb-hib-1` (`easy`) What is the difference between lazy loading and eager loading in Hibernate?
- `jb-hib-5` (`easy`) What are the main entity lifecycle states in Hibernate?
- `jb-hib-2` (`medium`) **[common]** What is the N+1 query problem, and how do you fix it?
- `jb-hib-3` (`medium`) Explain the difference between Hibernate's first-level and second-level cache.
- `jb-hib-4` (`hard`) What is optimistic versus pessimistic locking, and when do you use @Version?
- `jb-hib-6` (`hard`) Why can LazyInitializationException occur with open-in-view disabled, and how do you fix it cleanly?

### Spring Security (2 easy / 2 medium / 2 hard)

- `jb-sec-1` (`easy`) What is the difference between authentication and authorization?
- `jb-sec-5` (`easy`) What is the difference between role-based access control and authority-based checks in Spring Security?
- `jb-sec-2` (`medium`) Why do we hash passwords with BCrypt instead of encrypting or using SHA-256 directly?
- `jb-sec-3` (`medium`) How does stateless JWT authentication work inside the Spring Security filter chain?
- `jb-sec-4` (`hard`) How do you handle JWT revocation, refresh tokens, and CORS/CSRF safely in a web API?
- `jb-sec-6` (`hard`) How do you protect against broken object-level authorization when a logged-in user guesses another user's resource ID?

### REST APIs (2 easy / 2 medium / 2 hard)

- `jb-rest-1` (`easy`) What is the difference between PUT and PATCH in a REST API?
- `jb-rest-2` (`easy`) Which HTTP status codes do you return for 400, 401, 403, 404, and 409?
- `jb-rest-3` (`medium`) What does idempotency mean in REST, and why does it matter for retries?
- `jb-rest-5` (`medium`) How do you design consistent validation errors and pagination metadata in REST API responses?
- `jb-rest-4` (`hard`) How would you design API versioning and rate limiting for a public backend?
- `jb-rest-6` (`hard`) How do you determine a real visitor's IP safely for rate limiting behind reverse proxies without letting clients spoof X-Forwarded-For?

### Microservices (2 easy / 2 medium / 2 hard)

- `jb-ms-1` (`easy`) When would you choose a modular monolith over microservices?
- `jb-ms-5` (`easy`) Why should microservices avoid sharing the same database tables directly?
- `jb-ms-2` (`medium`) What problem does an API Gateway solve in a microservices architecture?
- `jb-ms-3` (`medium`) How does the Circuit Breaker pattern protect downstream services?
- `jb-ms-4` (`hard`) How do you maintain data consistency across microservices without distributed two-phase locks?
- `jb-ms-6` (`hard`) How do correlation IDs and distributed tracing help debug a slow request spanning five microservices?

### Kafka (2 easy / 2 medium / 2 hard)

- `jb-kaf-1` (`easy`) What is a Kafka topic, partition, and consumer group?
- `jb-kaf-5` (`easy`) Why might you use Kafka instead of a synchronous REST call between two services?
- `jb-kaf-2` (`medium`) How does Kafka guarantee message ordering, and within what scope?
- `jb-kaf-3` (`medium`) How do you handle poison-pill messages or repeated failures using a dead-letter topic?
- `jb-kaf-4` (`hard`) How do you design idempotent Kafka consumers under at-least-once delivery?
- `jb-kaf-6` (`hard`) What causes consumer lag and rebalance storms, and how do you tune poll settings and partitions to fix them?

### Docker (2 easy / 2 medium / 2 hard)

- `jb-doc-1` (`easy`) What is the difference between a Docker image and a Docker container?
- `jb-doc-5` (`easy`) Why should you pass secrets via environment variables at runtime instead of baking them into a Dockerfile?
- `jb-doc-2` (`medium`) Why do we use multi-stage Docker builds for Java Spring Boot apps?
- `jb-doc-3` (`medium`) What is the difference between COPY and ADD, and CMD and ENTRYPOINT?
- `jb-doc-4` (`hard`) How do you keep Spring Boot container images small, secure, and memory-safe on tight limits?
- `jb-doc-6` (`hard`) How do Docker layer caching and graceful SIGTERM handling improve CI build speed and zero-downtime restarts?

### Git (2 easy / 2 medium / 2 hard)

- `jb-git-1` (`easy`) What is the difference between git merge and git rebase?
- `jb-git-2` (`easy`) What is the difference between git revert and git reset?
- `jb-git-3` (`medium`) How do you safely resolve a complex merge conflict during a release?
- `jb-git-5` (`medium`) When would you use git cherry-pick or git stash during day-to-day bug fixing?
- `jb-git-4` (`hard`) How would you recover commits after an accidental hard reset or remove a secret pushed to Git?
- `jb-git-6` (`hard`) How do you use git bisect and interactive rebase to locate a regression and keep a shared main branch clean?

### Testing (2 easy / 2 medium / 2 hard)

- `jb-tst-1` (`easy`) What is the difference between a unit test and an integration test?
- `jb-tst-5` (`easy`) What is the Arrange-Act-Assert pattern, and why keep tests focused on one behavior?
- `jb-tst-2` (`medium`) How do @Mock and @InjectMocks differ from @MockitoBean or @MockBean in Spring tests?
- `jb-tst-3` (`medium`) When would you use @WebMvcTest instead of @SpringBootTest?
- `jb-tst-4` (`hard`) How do you test database queries and external HTTP APIs reliably without flaky tests?
- `jb-tst-6` (`hard`) How do you test retry logic, timeouts, and concurrent race conditions deterministically in CI?

## Frontend (`frontend.json`)

### HTML/Semantics (2 easy / 2 medium / 2 hard)

- `fe-html-1` (`easy`) What is semantic HTML, and why does it matter for SEO and accessibility?
- `fe-html-2` (`easy`) What is the difference between block-level and inline elements in HTML?
- `fe-html-3` (`medium`) What is the difference between async and defer attributes on a script tag?
- `fe-html-4` (`medium`) How do HTML form validation attributes work with custom client-side checks?
- `fe-html-5` (`hard`) How do you structure a document so screen readers and search engines parse complex layouts cleanly?
- `fe-html-6` (`hard`) When would you choose Canvas versus SVG versus standard DOM elements for interactive graphics?

### CSS/Layout (2 easy / 2 medium / 2 hard)

- `fe-css-1` (`easy`) Explain the CSS box model and how box-sizing: border-box changes sizing.
- `fe-css-2` (`easy`) When should you use Flexbox versus CSS Grid for a layout?
- `fe-css-3` (`medium`) How does CSS specificity decide which style wins when rules conflict?
- `fe-css-4` (`medium`) What is the difference between relative, absolute, fixed, and sticky positioning?
- `fe-css-5` (`hard`) How do CSS stacking contexts work, and why does z-index sometimes seem ignored?
- `fe-css-6` (`hard`) How do you prevent layout shifts and maintain consistent spacing across desktop and 375px mobile screens?

### JavaScript Core (2 easy / 2 medium / 2 hard)

- `fe-js-1` (`easy`) **[common]** What is the difference between == and ===?
- `fe-js-2` (`easy`) **[common]** What is a closure?
- `fe-js-3` (`medium`) How do var, let, and const differ in scope, hoisting, and reassignment?
- `fe-js-4` (`medium`) How is the value of this determined in regular functions versus arrow functions?
- `fe-js-5` (`hard`) Explain prototypal inheritance in JavaScript and how ES6 classes map onto it.
- `fe-js-6` (`hard`) How do shallow copy and deep copy differ, and what edge cases break JSON.parse(JSON.stringify())?

### Async/Promises (2 easy / 2 medium / 2 hard)

- `fe-async-1` (`easy`) What is a Promise in JavaScript, and what are its three states?
- `fe-async-2` (`easy`) How does async/await make asynchronous code easier to read than callback chains?
- `fe-async-3` (`medium`) **[common]** How does the event loop work?
- `fe-async-4` (`medium`) What is the difference between Promise.all, Promise.allSettled, and Promise.race?
- `fe-async-5` (`hard`) In what order do microtasks and macrotasks execute when Promises and setTimeout run together?
- `fe-async-6` (`hard`) How do you cancel stale fetch requests using AbortController to prevent UI race conditions?

### Browser/DOM (2 easy / 2 medium / 2 hard)

- `fe-dom-1` (`easy`) What is the difference between localStorage, sessionStorage, and cookies?
- `fe-dom-2` (`easy`) What is event bubbling versus event capturing in the DOM?
- `fe-dom-3` (`medium`) What is event delegation, and why is it useful for dynamic lists or tables?
- `fe-dom-4` (`medium`) What is the difference between debouncing and throttling, and where do you use each?
- `fe-dom-5` (`hard`) What triggers browser reflow versus repaint, and how do you avoid layout thrashing?
- `fe-dom-6` (`hard`) Walk through the critical rendering path from receiving HTML to pixels appearing on screen.

### React (2 easy / 2 medium / 2 hard)

- `fe-react-1` (`easy`) What is the difference between props and state in React?
- `fe-react-2` (`easy`) Why does React require a unique, stable key prop when rendering lists?
- `fe-react-3` (`medium`) **[common]** What causes a React component to re-render?
- `fe-react-4` (`medium`) How does the useEffect dependency array work, and why is a cleanup function important?
- `fe-react-5` (`hard`) When do useMemo and useCallback genuinely help, and when do they add unnecessary overhead?
- `fe-react-6` (`hard`) How do React Error Boundaries and Suspense help build resilient component trees?

### State Management (2 easy / 2 medium / 2 hard)

- `fe-state-1` (`easy`) What is prop drilling, and how can you avoid it?
- `fe-state-2` (`easy`) When is local component state better than global state?
- `fe-state-3` (`medium`) What are the trade-offs between React Context and a dedicated store like Redux Toolkit or Zustand?
- `fe-state-4` (`medium`) Why should server cache state be handled differently from UI client state?
- `fe-state-5` (`hard`) How do you implement optimistic UI updates and roll them back safely if the API fails?
- `fe-state-6` (`hard`) How do you stop React Context updates from triggering unnecessary re-renders across unrelated consumers?

### TypeScript (2 easy / 2 medium / 2 hard)

- `fe-ts-1` (`easy`) What is the difference between any and unknown in TypeScript?
- `fe-ts-2` (`easy`) What is the difference between a type alias and an interface in TypeScript?
- `fe-ts-3` (`medium`) How do generics make reusable React components and helper functions safer?
- `fe-ts-4` (`medium`) What are discriminated unions, and how do type guards narrow them safely?
- `fe-ts-5` (`hard`) How do utility types like Pick, Omit, Partial, and Record reduce duplicate API types?
- `fe-ts-6` (`hard`) Why do you still need runtime schema validation when your frontend uses strict TypeScript?

### Performance (2 easy / 2 medium / 2 hard)

- `fe-perf-1` (`easy`) Why does lazy loading images and below-the-fold sections improve initial load time?
- `fe-perf-2` (`easy`) What is the difference between minification, compression, and tree-shaking?
- `fe-perf-3` (`medium`) Explain the Core Web Vitals metrics LCP, CLS, and INP in plain words.
- `fe-perf-4` (`medium`) How does code splitting with dynamic imports shrink the initial JavaScript bundle?
- `fe-perf-5` (`hard`) **[common]** How would you speed up a slow page?
- `fe-perf-6` (`hard`) How would you render a list of 10,000 rows smoothly without freezing the browser?

### Accessibility (2 easy / 2 medium / 2 hard)

- `fe-a11y-1` (`easy`) Why should clickable controls use a native button element instead of a div?
- `fe-a11y-2` (`easy`) What are alt text and label associations used for in accessible forms?
- `fe-a11y-3` (`medium`) When should you use ARIA attributes, and what does the first rule of ARIA say?
- `fe-a11y-4` (`medium`) How do you manage keyboard navigation and focus states for interactive dialogs and dropdowns?
- `fe-a11y-5` (`hard`) How do you implement a proper focus trap in a modal and restore focus when it closes?
- `fe-a11y-6` (`hard`) How do ARIA live regions announce dynamic updates without overwhelming screen reader users?

### Testing (2 easy / 2 medium / 2 hard)

- `fe-test-1` (`easy`) What is the difference between unit, integration, and end-to-end frontend tests?
- `fe-test-2` (`easy`) Why does React Testing Library encourage querying by role or label instead of CSS classes?
- `fe-test-3` (`medium`) How do you test an async component that fetches data and shows loading and error states?
- `fe-test-4` (`medium`) How should you mock network requests cleanly without tightly coupling tests to fetch internals?
- `fe-test-5` (`hard`) How do you keep end-to-end Playwright or Cypress suites fast and free from flaky timing failures?
- `fe-test-6` (`hard`) What visual, accessibility, and keyboard checks should run automatically in CI before merging UI changes?

### Security/REST (2 easy / 2 medium / 2 hard)

- `fe-sec-1` (`easy`) What is CORS, and why does it show up in browsers but not in curl?
- `fe-sec-2` (`easy`) What is the difference between a 401 Unauthorized and a 403 Forbidden API response?
- `fe-sec-3` (`medium`) What is Cross-Site Scripting (XSS), and how does React help prevent it by default?
- `fe-sec-4` (`medium`) Why is storing JWT access tokens in localStorage risky compared to HttpOnly cookies?
- `fe-sec-5` (`hard`) How does a Content Security Policy (CSP) limit the damage if a third-party script is compromised?
- `fe-sec-6` (`hard`) How do you handle CSRF protection and silent token refresh cleanly across multiple open browser tabs?

## Python (`python.json`)

### Python Core (2 easy / 2 medium / 2 hard)

- `py-core-1` (`easy`) What is the difference between is and == in Python?
- `py-core-2` (`easy`) What are mutable versus immutable types in Python, and give two examples of each?
- `py-core-3` (`medium`) Why is using a mutable default argument like def f(x=[]) a bug in Python?
- `py-core-4` (`medium`) How do shallow copy and deep copy behave on nested lists and dicts?
- `py-core-5` (`hard`) How does Python's LEGB scope resolution rule work, including nonlocal and global?
- `py-core-6` (`hard`) What are metaclasses or descriptors in Python, and when would you actually avoid them?

### Data Structures (2 easy / 2 medium / 2 hard)

- `py-ds-1` (`easy`) **[common]** What is the difference between a list and a tuple?
- `py-ds-2` (`easy`) When would you choose a set or dict instead of a list for lookups?
- `py-ds-3` (`medium`) Why can tuples containing only immutable elements be dict keys, while lists cannot?
- `py-ds-4` (`medium`) What are the time complexities of inserting at the start versus the end of a list compared to collections.deque?
- `py-ds-5` (`hard`) How does Python's dict preserve insertion order and handle hash collisions internally?
- `py-ds-6` (`hard`) How do you pick between dataclasses, TypedDict, and NamedTuple for structured data?

### OOP (2 easy / 2 medium / 2 hard)

- `py-oop-1` (`easy`) What is the difference between instance methods, @classmethod, and @staticmethod?
- `py-oop-2` (`easy`) What is the purpose of __init__ and __str__ versus __repr__?
- `py-oop-3` (`medium`) How does @property help validate attribute access without changing the public API?
- `py-oop-4` (`medium`) What is the difference between abstract base classes (ABC) and typing.Protocol?
- `py-oop-5` (`hard`) Explain Python's Method Resolution Order (MRO) and how super() behaves with multiple inheritance.
- `py-oop-6` (`hard`) When does using __slots__ save memory, and what features do you give up?

### Functions/Decorators (2 easy / 2 medium / 2 hard)

- `py-fn-1` (`easy`) What do *args and **kwargs do in a Python function signature?
- `py-fn-2` (`easy`) What is the difference between an iterable, an iterator, and a list comprehension?
- `py-fn-3` (`medium`) **[common]** What are decorators?
- `py-fn-4` (`medium`) **[common]** How do generators work?
- `py-fn-5` (`hard`) Why should decorators use functools.wraps, and how do you write a decorator that accepts arguments?
- `py-fn-6` (`hard`) How do you build a custom context manager using __enter__/__exit__ or contextlib.contextmanager?

### Async/Concurrency (2 easy / 2 medium / 2 hard)

- `py-async-1` (`easy`) What is the difference between I/O-bound work and CPU-bound work?
- `py-async-2` (`easy`) What does the async def and await syntax do in Python?
- `py-async-3` (`medium`) How do you run multiple coroutines concurrently with asyncio.gather, and what happens if one raises an exception?
- `py-async-4` (`medium`) Why does calling blocking code like time.sleep() inside an async endpoint stall the event loop?
- `py-async-5` (`hard`) **[common]** When would you use threads, processes or asyncio?
- `py-async-6` (`hard`) How do you apply backpressure, timeouts, and graceful shutdown to an async worker or Celery queue?

### Memory/GIL (2 easy / 2 medium / 2 hard)

- `py-mem-1` (`easy`) What is reference counting in CPython?
- `py-mem-2` (`easy`) Why does a generator use far less memory than building a full list for a large file?
- `py-mem-3` (`medium`) **[common]** What is the GIL?
- `py-mem-4` (`medium`) How does Python's cyclic garbage collector clean up objects that reference each other?
- `py-mem-5` (`hard`) How would you find and fix a memory leak in a long-running Python backend service?
- `py-mem-6` (`hard`) Why can C extensions like NumPy release the GIL and run CPU work in parallel across cores?

### Standard Library (2 easy / 2 medium / 2 hard)

- `py-std-1` (`easy`) Why is pathlib.Path preferred over raw string paths with os.path?
- `py-std-2` (`easy`) Why should production services use the logging module instead of print statements?
- `py-std-3` (`medium`) How do collections.Counter and defaultdict simplify grouping and counting logic?
- `py-std-4` (`medium`) How do you handle time zones safely in Python using timezone-aware datetime objects?
- `py-std-5` (`hard`) What risks come with functools.lru_cache on methods, unhashable arguments, or unbounded keys?
- `py-std-6` (`hard`) How can itertools help stream and transform large datasets without loading everything into RAM?

### Django/FastAPI (2 easy / 2 medium / 2 hard)

- `py-web-1` (`easy`) When would you choose FastAPI versus Django for a new backend project?
- `py-web-2` (`easy`) How does Pydantic validate request and response payloads in FastAPI?
- `py-web-3` (`medium`) What is the difference between WSGI and ASGI servers like Gunicorn and Uvicorn?
- `py-web-4` (`medium`) How does dependency injection work in FastAPI with Depends()?
- `py-web-5` (`hard`) How do Django middleware, signals, and class-based views interact during a request lifecycle?
- `py-web-6` (`hard`) How do you prevent slow synchronous endpoints from starving worker capacity in a FastAPI production deployment?

### Databases/ORM (2 easy / 2 medium / 2 hard)

- `py-db-1` (`easy`) What is an ORM like SQLAlchemy or Django ORM, and why use parameterized queries?
- `py-db-2` (`easy`) Why do we use schema migration tools like Alembic or Django migrations?
- `py-db-3` (`medium`) In Django ORM, what is the difference between select_related and prefetch_related?
- `py-db-4` (`medium`) How do SQLAlchemy sessions manage transactions, and why must you close them cleanly per request?
- `py-db-5` (`hard`) How do you prevent race conditions on concurrent inventory or balance updates using database locks?
- `py-db-6` (`hard`) How do you run zero-downtime schema migrations on a large, active Postgres or MySQL table?

### APIs (2 easy / 2 medium / 2 hard)

- `py-api-1` (`easy`) What makes a REST API endpoint idempotent, and which HTTP methods should be idempotent?
- `py-api-2` (`easy`) How should you validate query parameters and return clear error messages on bad requests?
- `py-api-3` (`medium`) Compare offset pagination versus cursor-based pagination for large growing feeds.
- `py-api-4` (`medium`) How do you design consistent exception handling and structured error responses across an API?
- `py-api-5` (`hard`) How do you design retries with exponential backoff and idempotency keys when calling flaky third-party APIs?
- `py-api-6` (`hard`) How do you verify webhook signatures and prevent replay attacks safely?

### Testing (2 easy / 2 medium / 2 hard)

- `py-test-1` (`easy`) What is a pytest fixture, and why is it cleaner than duplicating setup code?
- `py-test-2` (`easy`) What is the difference between a unit test and an integration test?
- `py-test-3` (`medium`) How does @pytest.mark.parametrize help cover edge cases cleanly?
- `py-test-4` (`medium`) How do monkeypatch and unittest.mock differ when isolating external HTTP calls?
- `py-test-5` (`hard`) How do you test database-backed API endpoints in parallel without state leaking between tests?
- `py-test-6` (`hard`) How do you test async FastAPI routes and Celery background tasks deterministically?

### Packaging/Git (2 easy / 2 medium / 2 hard)

- `py-pkg-1` (`easy`) Why should every Python project use a virtual environment?
- `py-pkg-2` (`easy`) What is the difference between git fetch, git pull, and git merge?
- `py-pkg-3` (`medium`) Why is pinning dependencies in a lockfile or requirements file important for deployments?
- `py-pkg-4` (`medium`) What role does pyproject.toml play in modern Python packaging and tooling?
- `py-pkg-5` (`hard`) How do you build a slim, secure, reproducible Docker image for a Python web service?
- `py-pkg-6` (`hard`) How do you safely handle a leaked secret committed to Git history and prevent future leaks in CI?

## Data Analyst (`data-analyst.json`)

### SQL Fundamentals (2 easy / 2 medium / 2 hard)

- `da-sql-1` (`easy`) **[common]** What is the difference between WHERE and HAVING?
- `da-sql-2` (`easy`) What is the difference between COUNT(*), COUNT(column), and COUNT(DISTINCT column)?
- `da-sql-3` (`medium`) In what logical order does SQL execute SELECT, FROM, WHERE, GROUP BY, HAVING, and ORDER BY?
- `da-sql-4` (`medium`) How do you handle NULL values in filters and aggregations, and why does col = NULL fail?
- `da-sql-5` (`hard`) How would you use CTEs and conditional aggregation with CASE WHEN to build a funnel summary in one query?
- `da-sql-6` (`hard`) How do you spot and optimize a slow analytical query scanning millions of rows?

### Joins/Window Functions (2 easy / 2 medium / 2 hard)

- `da-jw-1` (`easy`) **[common]** Explain the types of SQL joins.
- `da-jw-2` (`easy`) What is the difference between UNION and UNION ALL?
- `da-jw-3` (`medium`) **[common]** What is the difference between RANK and DENSE_RANK?
- `da-jw-4` (`medium`) How is a window function different from GROUP BY when calculating running totals?
- `da-jw-5` (`hard`) How would you use LAG or LEAD to compute month-over-month retention or detect inactive customer gaps?
- `da-jw-6` (`hard`) How can an unintended many-to-many join inflate revenue sums, and how do you catch it before reporting?

### Data Cleaning (2 easy / 2 medium / 2 hard)

- `da-clean-1` (`easy`) How do you find and remove duplicate rows safely in SQL or Pandas?
- `da-clean-2` (`easy`) Why do inconsistent date formats, casing, and trailing spaces break joins and reports?
- `da-clean-3` (`medium`) **[common]** How do you handle missing values?
- `da-clean-4` (`medium`) How do you distinguish a genuine business outlier from a data-entry error?
- `da-clean-5` (`hard`) What automated data quality checks would you put in place before feeding a dashboard?
- `da-clean-6` (`hard`) When can dropping missing rows introduce survivorship or selection bias in your conclusions?

### Statistics (2 easy / 2 medium / 2 hard)

- `da-stat-1` (`easy`) When is the median a better summary than the mean?
- `da-stat-2` (`easy`) Why does correlation not imply causation? Give a simple example.
- `da-stat-3` (`medium`) What do standard deviation and interquartile range (IQR) tell you about a dataset?
- `da-stat-4` (`medium`) Explain what a p-value and a confidence interval mean in plain business English.
- `da-stat-5` (`hard`) What is Simpson's paradox, and how can aggregating segments reverse an apparent trend?
- `da-stat-6` (`hard`) How do you analyze heavily skewed metrics like revenue per user without letting whales distort decisions?

### Excel (2 easy / 2 medium / 2 hard)

- `da-xl-1` (`easy`) What is a Pivot Table, and when is it faster than writing formulas?
- `da-xl-2` (`easy`) What is the difference between relative ($A1, A$1) and absolute ($A$1) cell references?
- `da-xl-3` (`medium`) Why is XLOOKUP or INDEX/MATCH preferred over VLOOKUP?
- `da-xl-4` (`medium`) How do SUMIFS and COUNTIFS work with multiple criteria and date ranges?
- `da-xl-5` (`hard`) How do you use Power Query to replace manual weekly copy-paste cleaning in Excel?
- `da-xl-6` (`hard`) How do you audit and safeguard a complex spreadsheet model against silent formula errors?

### Power BI/Tableau (2 easy / 2 medium / 2 hard)

- `da-bi-1` (`easy`) What is the difference between a bar chart, line chart, and histogram, and when do you use each?
- `da-bi-2` (`easy`) What is the difference between a measure and a calculated column in Power BI or Tableau?
- `da-bi-3` (`medium`) Why is a star schema data model better than one wide flat table in BI tools?
- `da-bi-4` (`medium`) Explain filter context in Power BI DAX CALCULATE or Tableau LOD expressions.
- `da-bi-5` (`hard`) How would you diagnose and fix a slow Power BI or Tableau dashboard with millions of rows?
- `da-bi-6` (`hard`) How do you design row-level security and incremental refresh for executive dashboards?

### Python/Pandas (2 easy / 2 medium / 2 hard)

- `da-pd-1` (`easy`) What is the difference between .loc and .iloc in Pandas?
- `da-pd-2` (`easy`) How do you filter rows and group data to compute averages in Pandas?
- `da-pd-3` (`medium`) How does pd.merge differ from pd.concat, and how do you avoid unexpected duplicate rows?
- `da-pd-4` (`medium`) Why are vectorized Pandas or NumPy operations much faster than iterating with iterrows()?
- `da-pd-5` (`hard`) How do you process a multi-gigabyte CSV file in Pandas without running out of memory?
- `da-pd-6` (`hard`) How do you reshape wide tables to tidy long format and compute rolling 7-day metrics cleanly?

### Exploratory Analysis (2 easy / 2 medium / 2 hard)

- `da-eda-1` (`easy`) What are the first five checks you run when you receive an unfamiliar dataset?
- `da-eda-2` (`easy`) Why is segmenting metrics by region, channel, or device important during EDA?
- `da-eda-3` (`medium`) How do you check whether a sudden spike or drop is seasonality versus a real change?
- `da-eda-4` (`medium`) How do you build a cohort analysis table to see whether new users retain better over time?
- `da-eda-5` (`hard`) **[common]** Sales dropped last month. How would you investigate?
- `da-eda-6` (`hard`) Conversion rate fell while traffic doubled. Walk through how you would isolate mix shift versus UX bugs.

### Metrics/KPIs (2 easy / 2 medium / 2 hard)

- `da-kpi-1` (`easy`) What is the difference between a metric and a Key Performance Indicator (KPI)?
- `da-kpi-2` (`easy`) What is a vanity metric? Give one example and a better alternative.
- `da-kpi-3` (`medium`) How would you define daily active users, churn rate, and retention rate precisely for a SaaS app?
- `da-kpi-4` (`medium`) What are guardrail metrics, and why pair them with your primary business KPI?
- `da-kpi-5` (`hard`) How do you handle conflicting KPI definitions across sales, finance, and product teams?
- `da-kpi-6` (`hard`) Design a North Star metric and supporting driver tree for an e-commerce checkout team.

### A/B Testing (2 easy / 2 medium / 2 hard)

- `da-ab-1` (`easy`) What are the control group, treatment group, and null hypothesis in an A/B test?
- `da-ab-2` (`easy`) Why do we randomize users before running an A/B test?
- `da-ab-3` (`medium`) What factors determine the required sample size and run duration of an experiment?
- `da-ab-4` (`medium`) What is the difference between statistical significance and practical business significance?
- `da-ab-5` (`hard`) Why is peeking at p-values daily and stopping an experiment early dangerous?
- `da-ab-6` (`hard`) What is sample ratio mismatch (SRM), and how would you debug it before trusting test results?

### Business Communication (2 easy / 2 medium / 2 hard)

- `da-comm-1` (`easy`) How do you tailor a data presentation differently for engineers versus non-technical managers?
- `da-comm-2` (`easy`) What makes a dashboard cluttered versus easy to act on in five seconds?
- `da-comm-3` (`medium`) How do you clarify a vague request like 'Pull me some user engagement numbers'?
- `da-comm-4` (`medium`) How do you present uncertainty or caveats in your analysis without losing credibility?
- `da-comm-5` (`hard`) Tell me how you would push back respectfully when a stakeholder asks for data only to confirm a preset opinion.
- `da-comm-6` (`hard`) Walk through turning a messy business question into a metric framework, recommendation, and measured follow-up.

## AI/ML (`ai-ml.json`)

### Math/Statistics (2 easy / 2 medium / 2 hard)

- `ml-math-1` (`easy`) What does a dot product measure geometrically between two vectors?
- `ml-math-2` (`easy`) What is conditional probability, and give a simple Bayes' theorem intuition?
- `ml-math-3` (`medium`) Why does gradient descent move in the opposite direction of the gradient?
- `ml-math-4` (`medium`) What is the intuition behind cross-entropy loss compared to mean squared error?
- `ml-math-5` (`hard`) How do eigenvalues and covariance matrices power dimensionality reduction like PCA?
- `ml-math-6` (`hard`) Why do vanishing or exploding gradients happen when multiplying Jacobians through deep layers?

### Data Preprocessing (2 easy / 2 medium / 2 hard)

- `ml-prep-1` (`easy`) Why do we split data into train, validation, and test sets?
- `ml-prep-2` (`easy`) Why is feature scaling important for KNN and gradient descent, but less so for decision trees?
- `ml-prep-3` (`medium`) **[common]** How do you handle imbalanced data?
- `ml-prep-4` (`medium`) What is data leakage, and how can fitting a scaler before splitting inflate test accuracy?
- `ml-prep-5` (`hard`) When should you use time-based or grouped splits instead of random k-fold cross-validation?
- `ml-prep-6` (`hard`) How do you safely handle missing data, rare categories, and outliers inside a production preprocessing pipeline?

### Supervised Learning (2 easy / 2 medium / 2 hard)

- `ml-sup-1` (`easy`) **[common]** What is overfitting, and how do you reduce it?
- `ml-sup-2` (`easy`) What is the difference between regression and classification?
- `ml-sup-3` (`medium`) **[common]** Explain the bias-variance trade-off.
- `ml-sup-4` (`medium`) How do bagging (Random Forest) and boosting (XGBoost) reduce errors differently?
- `ml-sup-5` (`hard`) Compare L1 (Lasso) and L2 (Ridge) regularization geometrically and in terms of feature sparsity.
- `ml-sup-6` (`hard`) How do you diagnose and fix a tree ensemble that performs strongly offline but generalizes poorly to new regions?

### Unsupervised Learning (2 easy / 2 medium / 2 hard)

- `ml-unsup-1` (`easy`) What is the difference between supervised and unsupervised learning?
- `ml-unsup-2` (`easy`) Walk through how K-Means clustering works step by step.
- `ml-unsup-3` (`medium`) How do you choose the number of clusters K using the elbow method or silhouette score?
- `ml-unsup-4` (`medium`) When is DBSCAN a better choice than K-Means?
- `ml-unsup-5` (`hard`) What are the limitations of PCA for nonlinear structure compared to UMAP or t-SNE, and why avoid clustering on t-SNE output?
- `ml-unsup-6` (`hard`) How would you design an unsupervised anomaly detection pipeline for transaction fraud with few labels?

### Evaluation Metrics (2 easy / 2 medium / 2 hard)

- `ml-eval-1` (`easy`) **[common]** What is the difference between precision and recall?
- `ml-eval-2` (`easy`) Why can accuracy be misleading on an imbalanced classification problem?
- `ml-eval-3` (`medium`) Compare MAE, MSE, and RMSE for regression, and when each penalty fits best.
- `ml-eval-4` (`medium`) What is the difference between ROC-AUC and PR-AUC when positive cases are rare?
- `ml-eval-5` (`hard`) How do you choose a classification probability threshold based on false-positive versus false-negative business cost?
- `ml-eval-6` (`hard`) How do you evaluate ranking systems or probability calibration beyond a single F1 number?

### Feature Engineering (2 easy / 2 medium / 2 hard)

- `ml-feat-1` (`easy`) What is the difference between one-hot encoding and ordinal encoding?
- `ml-feat-2` (`easy`) Why can removing redundant or constant features help a model?
- `ml-feat-3` (`medium`) How do you encode high-cardinality categorical columns like ZIP code without exploding dimensionality?
- `ml-feat-4` (`medium`) How do you create useful cyclical features for time columns like hour of day or month?
- `ml-feat-5` (`hard`) How do you apply target encoding safely inside cross-validation without leaking the label?
- `ml-feat-6` (`hard`) How do permutation importance and SHAP values help debug surprising model predictions?

### Neural Networks/DL (2 easy / 2 medium / 2 hard)

- `ml-dl-1` (`easy`) Why do neural networks need nonlinear activation functions like ReLU?
- `ml-dl-2` (`easy`) What is backpropagation at a high level?
- `ml-dl-3` (`medium`) How do Dropout and Batch Normalization help train deep networks?
- `ml-dl-4` (`medium`) What is the difference between SGD with momentum and the Adam optimizer?
- `ml-dl-5` (`hard`) Why do residual skip connections allow much deeper networks to train effectively?
- `ml-dl-6` (`hard`) How would you debug a deep learning model whose training loss stays completely flat?

### NLP/Transformers (2 easy / 2 medium / 2 hard)

- `ml-nlp-1` (`easy`) What are text tokenization and word or subword embeddings?
- `ml-nlp-2` (`easy`) How does cosine similarity compare two text embeddings?
- `ml-nlp-3` (`medium`) Why did self-attention replace RNNs for most sequence modeling tasks?
- `ml-nlp-4` (`medium`) Explain query, key, and value (Q, K, V) in scaled dot-product attention.
- `ml-nlp-5` (`hard`) Compare encoder-only (BERT), decoder-only (GPT), and encoder-decoder transformer architectures.
- `ml-nlp-6` (`hard`) Why does standard self-attention scale quadratically with sequence length, and what techniques reduce that cost?

### LLMs/RAG (2 easy / 2 medium / 2 hard)

- `ml-llm-1` (`easy`) What is a hallucination in an LLM, and why does it happen?
- `ml-llm-2` (`easy`) How does temperature affect the output of a language model?
- `ml-llm-3` (`medium`) **[common]** How does RAG work?
- `ml-llm-4` (`medium`) When should you use prompting or RAG instead of fine-tuning an LLM?
- `ml-llm-5` (`hard`) How do chunk size, hybrid BM25 plus vector search, and reranking improve RAG answer accuracy?
- `ml-llm-6` (`hard`) How do you evaluate a RAG application systematically for retrieval recall, faithfulness, and prompt injection risks?

### MLOps/Deployment (2 easy / 2 medium / 2 hard)

- `ml-ops-1` (`easy`) What is the difference between batch inference and real-time online inference?
- `ml-ops-2` (`easy`) Why should you version datasets, code, and model artifacts together?
- `ml-ops-3` (`medium`) What is the difference between data drift and concept drift in production?
- `ml-ops-4` (`medium`) How do you monitor model quality in production when ground-truth labels arrive weeks later?
- `ml-ops-5` (`hard`) How do shadow deployments and canary rollouts reduce risk when promoting a new model?
- `ml-ops-6` (`hard`) What trade-offs come with quantization, batching, and caching when cutting GPU inference latency and cost?

### Python/PyTorch/Scikit-learn (2 easy / 2 medium / 2 hard)

- `ml-code-1` (`easy`) Why do we call model.eval() and torch.no_grad() during PyTorch inference?
- `ml-code-2` (`easy`) Why should you wrap preprocessing and the estimator inside a Scikit-learn Pipeline?
- `ml-code-3` (`medium`) In PyTorch, what happens if you forget optimizer.zero_grad() inside the training loop?
- `ml-code-4` (`medium`) How does NumPy broadcasting work, and how can it silently create huge unintended matrices?
- `ml-code-5` (`hard`) How do you diagnose a GPU utilization bottleneck caused by PyTorch DataLoader workers or CPU preprocessing?
- `ml-code-6` (`hard`) How do you make ML training runs reproducible across random seeds, DataLoader shuffling, and library versions?

## Shared Round: Behavioural (`rounds/behavioural.json`)

### Teamwork

- `beh-team-1` (`easy`) Tell me about a time you worked well with a team to finish something important.
- `beh-team-2` (`medium`) Describe a situation where you had to help a teammate who was stuck.
- `beh-team-3` (`hard`) Tell me about a time you influenced a team decision without having formal authority.

### Conflict

- `beh-conf-1` (`easy`) Tell me about a disagreement you had with a teammate or peer and how you handled it.
- `beh-conf-2` (`medium`) Describe a time you disagreed with feedback or a design decision. What did you do?
- `beh-conf-3` (`hard`) Tell me about a time two people or teams had conflicting priorities and you helped resolve it.

### Deadlines

- `beh-dead-1` (`easy`) Tell me about a time you worked under a tight deadline and delivered on time.
- `beh-dead-2` (`medium`) Describe a time you realized you might miss a deadline. How did you communicate and act?
- `beh-dead-3` (`hard`) Tell me about a time you had to juggle multiple urgent tasks with competing deadlines.

### Mistakes

- `beh-mist-1` (`easy`) Tell me about a mistake you made in a project or task and what you learned from it.
- `beh-mist-2` (`medium`) Describe a bug or error you caused that affected others. How did you fix it and prevent a repeat?
- `beh-mist-3` (`hard`) Tell me about a technical decision that turned out wrong and how you corrected course.

### Learning

- `beh-learn-1` (`easy`) Tell me about a new tool or skill you learned quickly on your own.
- `beh-learn-2` (`medium`) Describe a time you received critical feedback and changed how you worked because of it.
- `beh-learn-3` (`hard`) Tell me about a time you had to solve an ambiguous problem with very little guidance.

## Shared Round: HR (`rounds/hr.json`)

### About yourself

- `hr-about-1` (`easy`) Walk me through your background and what makes you a strong fit for this role.
- `hr-about-2` (`easy`) What motivates you in your day-to-day work?

### Strengths and weaknesses

- `hr-sw-1` (`easy`) What are your biggest strengths, and can you share a brief example?
- `hr-sw-2` (`easy`) What is one weakness you are actively working to improve, and how?

### Why this role

- `hr-role-1` (`easy`) Why are you interested in this role and why are you looking for a change or your first opportunity?
- `hr-role-2` (`medium`) What do you look for in a team and manager to do your best work?

### Career goals

- `hr-goal-1` (`easy`) Where do you see yourself professionally over the next two to three years?
- `hr-goal-2` (`medium`) Which skills do you want to build next in your career, and why?

### Salary expectations

- `hr-sal-1` (`medium`) What are your salary expectations for this role?
- `hr-sal-2` (`medium`) How do you weigh compensation against learning and growth opportunities?

### Joining date

- `hr-join-1` (`easy`) How soon can you join if selected, and do you have a notice period?

### Relocation

- `hr-rel-1` (`easy`) Are you comfortable relocating or working in a hybrid or on-site schedule?
- `hr-rel-2` (`easy`) Do you have any location preferences or constraints we should know about?
