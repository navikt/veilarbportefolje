FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-21@sha256:7f564f0ffd02e75152c9038a695653d5acd2d4ccbfd18ffd18b65610357b6999
ENV TZ="Europe/Oslo"
COPY /target/veilarbportefolje.jar /app/app.jar
ENV JDK_JAVA_OPTIONS="-XX:MaxRAMPercentage=75"
CMD ["-jar", "/app/app.jar"]