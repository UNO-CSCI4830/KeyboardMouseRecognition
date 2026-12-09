#!/bin/bash
mvn clean compile exec:java -Dexec.mainClass="Main" -Dexec.args="$*"
