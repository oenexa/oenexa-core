plugins {
    `java-library`
}

dependencies {
    api(libs.spring.boot.starter.web)
    api(libs.spring.boot.starter.validation)
    api(libs.spring.boot.starter.data.jpa)
    api(libs.commons.lang3)
    api(libs.guava)
    api(libs.spring.kafka)
    api("com.fasterxml.jackson.core:jackson-databind")
    api("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")
    implementation(libs.spring.boot.starter)
}

