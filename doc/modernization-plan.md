# Reloy — Modernization Plan

## Background

Reloy was written in 2005 as a presentation demo and was partially updated for compatibility with a more recent J2EE container, but that effort was never completed. This document captures the assessed state of the codebase and the recommended path to make it deployable in a modern container with the least intrusive set of changes.

---

## Current Stack

| Component | Version | Status |
|-----------|---------|--------|
| Struts | 1.1 | Works on Tomcat 9; no Jakarta EE version exists |
| Hibernate | 2.x (`net.sf.hibernate.*`) | Incompatible with Java 9+; must upgrade |
| HSQLDB | 1.x | Works; upgrade to 2.7.x recommended |
| SiteMesh | 2.2.1 | Works on Tomcat 9 |
| DisplayTag | 1.0 | Works on Tomcat 9 |
| Build system | Ant + checked-in JARs | No dependency management; not portable |
| Java target | 1.4/5 source, Java 6 class files | Must recompile |

---

## Target Container: Apache Tomcat 9.0.x

The critical fork in the road is the **`javax.*` → `jakarta.*`** package rename introduced in Jakarta EE 9 (2020). Any container implementing that spec — Tomcat 10+, WildFly 27+, GlassFish 7+ — requires touching every import in every Java file and every TLD descriptor. Struts 1.x, Hibernate 2.x, and SiteMesh 2.x have no Jakarta EE releases.

**Apache Tomcat 9.0.x** is the correct target because:
- Uses `javax.servlet.*` — no package renames required anywhere in the source
- Actively maintained (EOL not before 2027)
- Implements Servlet 4.0 / JSP 2.3 — a clean superset of the Servlet 2.3 spec this app targets
- Current release: **9.0.106**
- Runs on Java 11–21

### Installation

```bash
wget https://dlcdn.apache.org/tomcat/tomcat-9/v9.0.106/bin/apache-tomcat-9.0.106.tar.gz
tar xzf apache-tomcat-9.0.106.tar.gz -C /opt
# Start:  /opt/apache-tomcat-9.0.106/bin/startup.sh
# Deploy: copy reloy.war to /opt/apache-tomcat-9.0.106/webapps/
```

Alternatively, use the Maven Tomcat 9 plugin for development (`mvn tomcat9:run`) without a separate installation.

---

## Recommended Changes

### Phase 1 — Make it build and run (low effort, ~2–4 hours)

The checked-in `.class` files will not run on modern JVMs. Hibernate 2.x uses CGLIB 2.0 and internal `sun.*` APIs removed in Java 9+.

| Change | Detail |
|--------|--------|
| Migrate Ant → Maven | Eliminates 20 checked-in JARs; removes hardcoded Windows `deploy.dir` path; enables `mvn tomcat9:run` |
| Upgrade Hibernate 2.x → 5.6.x | Hibernate 5.6 is the last `javax.persistence` release; still reads `.hbm.xml` mapping files (zero change to `User.hbm.xml`); replaces removed `net.sf.hibernate.*` package |
| Fix Hibernate API call sites | Rename ~10 imports in `HibernateUtil.java` and `HibernateUserDAO.java`; replace `Hibernate.STRING`-style type constants with Hibernate 5 equivalents |
| Set Java 11 as compiler target | Add `<maven.compiler.source>11</maven.compiler.source>` in POM |

Struts 1.3.10 (the final Apache release), SiteMesh 2.2.1, and DisplayTag 1.0 all deploy on Tomcat 9 with no source changes.

### Phase 2 — Fix incomplete and broken code (low effort, ~2 hours)

Leftover issues from the unfinished 2005→modern update:

- Uncomment `<message-resources>` in `struts-config.xml`
- Add the missing `sitemesh-page.tld` or remove the dead `<taglib>` declaration in `web.xml`
- Create or remove the missing `panel.jsp` decorator referenced in `decorators.xml`
- Fix unreachable null-check branch in `EditUserAction`
- Replace `System.out.println` debug output in `ViewUsersAction` with Log4j calls
- Add at minimum a required-field check to `UserInfoForm.validate()` (currently returns `null` unconditionally)

### Phase 3 — Optional quality improvements (medium effort, ~1 day)

Not required for deployment, but appropriate given the modernization context:

- Add JUnit 5 integration tests for the DAO layer using HSQLDB in-memory mode
- Replace the plaintext MySQL password in the commented-out `hibernate.cfg.xml` block with an environment variable placeholder (`${env.DB_PASSWORD}`)

---

## What to Explicitly Not Change

To keep changes non-intrusive, leave the following alone:

| Component | Reason |
|-----------|--------|
| Struts 1.x (→ 1.3.10) | Works on Tomcat 9; migrating to Struts 2 or Spring MVC is a framework rewrite |
| `.hbm.xml` mapping files | Hibernate 5 reads them natively; no reason to convert to JPA annotations |
| SiteMesh 2.2.1 | Works on Tomcat 9; SiteMesh 3 would require rewriting decorator JSPs |
| DisplayTag 1.0 | Works on Tomcat 9; replacing with a JS datatable is out of scope |
| HSQLDB | Embedded file-based DB is appropriate for a demo |
| JSP files | No changes needed; Struts taglibs are unchanged |

---

## Known Issues in Current State (Pre-Modernization)

- **No tests** — the JUnit task in `build.xml` is fully commented out; no test classes exist
- **`struts-config.xml`** — `<message-resources>` declaration is commented out
- **`web.xml`** — `config` init-param for `struts-config.xml` is commented out (relies on Struts default discovery)
- **`decorators.xml`** — references `panel.jsp` which does not exist
- **`web.xml`** — declares `sitemesh-page.tld` taglib which is not present in `WEB-INF/tlds/`
- **`UserInfoForm.validate()`** — always returns `null`; validation is entirely commented out
- **`EditUserAction`** — unreachable null-check branch after `form` has already been cast and used
- **`ViewUsersAction`** — uses `System.out.println` instead of Log4j
- **`hibernate.cfg.xml`** — plaintext MySQL password visible in a comment
- **`build.properties`** — hardcoded Windows absolute path; not portable
