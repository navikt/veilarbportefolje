FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-21

ENV TZ="Europe/Oslo"
COPY /target/veilarbportefolje.jar /app/app.jar

CMD ["java", "-jar", "/app/app.jar"]