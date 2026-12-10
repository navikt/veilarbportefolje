FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-21@sha256:a0df7262ab7c5f634abfca10e73f75be9a4df28b3e6cf9ebd45b795994e5b4a0
ENV TZ="Europe/Oslo"
COPY /target/veilarbportefolje.jar /app/app.jar
ENV JDK_JAVA_OPTIONS="-XX:MaxRAMPercentage=75"
CMD ["-jar", "/app/app.jar"]