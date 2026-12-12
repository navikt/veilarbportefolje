FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-21@sha256:86a5da523d1621675f17600e7c9c4319498c70fc3aae7d147e1864cd14f79f09
ENV TZ="Europe/Oslo"
COPY /target/veilarbportefolje.jar /app/app.jar
ENV JDK_JAVA_OPTIONS="-XX:MaxRAMPercentage=75"
CMD ["-jar", "/app/app.jar"]