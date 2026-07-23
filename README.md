---
title: reloy
description: Build, deploy, and validate the preserved Reloy legacy sample on Tomcat 9
ms.date: 2026-07-22
ms.topic: how-to
---

## Overview

Reloy was written in 2005 as part of a presentation to demonstrate basic implementations of several open source Java web libraries:

* Struts 1
* Hibernate 2
* HSQLDB
* DisplayTag
* SiteMesh

The application is intended as a preservation sample for the original Ant, JSP, Struts, Hibernate, DisplayTag, SiteMesh, and checked-in jar workflow. It is not compatible with Tomcat 10 because the Jakarta package rename would require a broad rewrite. It does run on Tomcat 9.

## Prerequisites

Validated local setup:

* Temurin JDK 8
* Apache Ant 1.10.x
* Apache Tomcat 9.0.120 at `/home/sam/opt/apache-tomcat-9.0.120`
* `curl` for HTTP checks

Tomcat 9 is the target because it still supports the `javax.*` servlet and JSP APIs used by the legacy libraries.

## Install JDK 8 and Ant

Using SDKMAN for JDK 8:

```bash
sdk install java 8.0.422-tem
sdk use java 8.0.422-tem
export JAVA_HOME="$SDKMAN_CANDIDATES_DIR/java/current"
export PATH="$JAVA_HOME/bin:$PATH"
```

Using Adoptium packages for JDK 8 on Debian or Ubuntu:

```bash
sudo apt update
sudo apt install -y wget gpg apt-transport-https

wget -qO - https://packages.adoptium.net/artifactory/api/gpg/key/public \
    | gpg --dearmor \
    | sudo tee /etc/apt/trusted.gpg.d/adoptium.gpg >/dev/null

source /etc/os-release
echo "deb https://packages.adoptium.net/artifactory/deb ${VERSION_CODENAME} main" \
    | sudo tee /etc/apt/sources.list.d/adoptium.list

sudo apt update
sudo apt install -y temurin-8-jdk
```

Install Ant:

```bash
sudo apt update
sudo apt install -y ant
```

Install Tomcat 9.0.120 under the expected local path when it is not already present:

```bash
mkdir -p /home/sam/opt
curl -fsSLO https://archive.apache.org/dist/tomcat/tomcat-9/v9.0.120/bin/apache-tomcat-9.0.120.tar.gz
tar -xzf apache-tomcat-9.0.120.tar.gz -C /home/sam/opt
chmod +x /home/sam/opt/apache-tomcat-9.0.120/bin/*.sh
```

Verify the toolchain:

```bash
java -version
javac -version
ant -version
/home/sam/opt/apache-tomcat-9.0.120/bin/version.sh
```

## Build and Test on Tomcat 9

Run the preserved Ant build:

```bash
cd /home/sam/projects/reloy
ant clean
ant build
```

Deploy to the local Tomcat 9 installation without changing `build.properties`:

```bash
ant -Ddeploy.dir=/home/sam/opt/apache-tomcat-9.0.120/webapps deploy
test -f /home/sam/opt/apache-tomcat-9.0.120/webapps/reloy.war
```

When you need to verify fresh-schema changes such as username uniqueness or not-null constraints, stop Tomcat, remove the local HSQLDB files, and restart Tomcat before running the HTTP checks:

```bash
/home/sam/opt/apache-tomcat-9.0.120/bin/shutdown.sh
rm -f stp_database.properties stp_database.script
/home/sam/opt/apache-tomcat-9.0.120/bin/startup.sh
```

Start Tomcat and validate the legacy pages:

```bash
/home/sam/opt/apache-tomcat-9.0.120/bin/startup.sh
curl -I http://localhost:8080/reloy/
curl -s http://localhost:8080/reloy/menu.jsp | head -40
curl -s http://localhost:8080/reloy/viewusers.do | head -80
```

Stop Tomcat when finished:

```bash
/home/sam/opt/apache-tomcat-9.0.120/bin/shutdown.sh
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/reloy/ || true
```

After shutdown, the final curl check should return `000` or fail to connect.

## Expected Validation Results

The Tomcat 9 validation should demonstrate:

* Struts action routing for `*.do` requests
* Hibernate 2 configuration and HSQLDB persistence
* DisplayTag table rendering on `viewusers.do`
* SiteMesh decoration around JSP and action responses
* Runtime packaging without servlet container API jars in `WEB-INF/lib`

`ant build` may emit an Ant `includeantruntime` warning and Java unchecked-operation notes. These warnings do not block the preservation build.

## Known Local-Demo Caveats

This repository preserves legacy libraries for demonstration. Treat the app as a local sample, not production software.

Known follow-up items include:

* Tomcat may warn about the unused missing `sitemesh-page.tld` declaration.
* Tomcat shutdown may report legacy cleanup warnings from HSQLDB or old XML libraries.
* DisplayTag table rendering is validated, but export-download parameters may need a dedicated check if export files matter.
* Log4j 1.x and other bundled jars are old and should remain local-demo-only unless a separate modernization pass replaces them.
