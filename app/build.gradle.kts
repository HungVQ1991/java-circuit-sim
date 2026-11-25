plugins {
    application
    id("org.openjfx.javafxplugin") version "0.1.0"
}

javafx {
    version = "25.0.5"
    modules("javafx.controls", "javafx.fxml")
}

dependencies {
    implementation(project(":core"))
}

application {
    mainClass = "circuitsim.app.Launcher"
    applicationName = "CircuitSim"
    applicationDefaultJvmArgs = listOf("--enable-native-access=javafx.graphics")
}
