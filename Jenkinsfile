def jenkinsBaseUrl = env.JENKINS_URL
def jobName        = env.JOB_NAME
def buildNumber    = env.BUILD_NUMBER
def buildUrl       = "${jenkinsBaseUrl}job/${jobName}/${buildNumber}/"

pipeline {
    agent any

    options {
        timestamps()
        timeout(time: 30, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '15'))
    }

    environment {
        APP_NAME       = 'document-history-keeper'
        CONTAINER_NAME = "${APP_NAME}"
        IMAGE_NAME     = "quarkus/${APP_NAME}"
        IMAGE_TAG      = "${BUILD_NUMBER}"
        CONTAINER_PORT = '8080'              // порт внутри контейнера (Quarkus)
        HOST_PORT      = '8082'              // публикуется на 127.0.0.1
        DOCKER_NETWORK = 'wowdb'    // ⚠ заменить на сеть, где живёт postgres
    }

    stages {
        stage('Prepare') {
            steps {
                sh 'java -version 2>&1'
                sh './gradlew --version'
                echo "Build URL: ${buildUrl}"
            }
        }

        stage('Jar build') {
            steps {
                // build уже запускает quarkusBuild с типом fast-jar по умолчанию
                sh './gradlew clean build -x test -x check'
            }
        }

        stage('spotbugs & checkstyle') {
            steps {
                // build уже запускает quarkusBuild с типом fast-jar по умолчанию
                sh './gradlew spotbugsMain checkstyleMain'
            }
        }

//         stage('Unit tests') {
//             steps {
//                 sh './gradlew test'
//             }
//             post {
//                 always {
//                     junit allowEmptyResults: true, testResults: 'build/test-results/test/*.xml'
//                 }
//             }
//         }

        stage('Docker build') {
            steps {
                sh """
                    docker build \
                      -f src/main/docker/Dockerfile.jvm \
                      -t ${env.IMAGE_NAME}:latest \
                      -t ${env.IMAGE_NAME}:${env.IMAGE_TAG} \
                      .
                """
            }
        }

        stage('Replace container') {
            steps {
                sh """
                    docker stop ${env.CONTAINER_NAME} 2>/dev/null || true
                    docker rm   ${env.CONTAINER_NAME} 2>/dev/null || true
                """
            }
        }

        stage('Run container') {
            steps {
                withCredentials([
                    string(credentialsId: 'DB_URL',      variable: 'DB_URL'),
                    string(credentialsId: 'DB_PORT',     variable: 'DB_PORT'),
                    string(credentialsId: 'DB_NAME',     variable: 'DB_NAME'),
                    string(credentialsId: 'DB_USER',     variable: 'DB_USER'),
                    string(credentialsId: 'DB_PASSWORD', variable: 'DB_PASSWORD')
                ]) {
                    sh '''
                        docker run -d \
                          --name "$CONTAINER_NAME" \
                          --restart unless-stopped \
                          --network "$DOCKER_NETWORK" \
                          -p 127.0.0.1:"$HOST_PORT":"$CONTAINER_PORT" \
                          -e QUARKUS_HTTP_HOST=0.0.0.0 \
                          -e QUARKUS_HTTP_PORT="$CONTAINER_PORT" \
                          -e DB_URL="$DB_URL" \
                          -e DB_PORT="$DB_PORT" \
                          -e DB_NAME="$DB_NAME" \
                          -e DB_USER="$DB_USER" \
                          -e DB_PASSWORD="$DB_PASSWORD" \
                          "$IMAGE_NAME:latest"
                    '''
                }
            }
        }
    }

    post {
        failure {
            sh "docker logs --tail 200 ${env.CONTAINER_NAME} 2>/dev/null || true"
        }
    }
}