pipeline {
    agent any

    environment {
        JAVA_HOME = '/usr/lib/jvm/java-17-openjdk-amd64'
        PATH = "${JAVA_HOME}/bin:${env.PATH}"
        IMAGE_REPOSITORY = 'manef99/student-management-ci-cd'
    }

    stages {
        stage('Checkout') {
            steps {
                git branch: 'main',
                    url: 'https://github.com/Ma9nef/student_managment.git'
            }
        }

        stage('Build and test') {
            steps {
                sh 'bash ./mvnw clean verify'
            }
            post {
                always {
                    junit testResults: 'target/surefire-reports/TEST-*.xml',
                          allowEmptyResults: true
                }
            }
        }

        stage('SonarQube analysis') {
            steps {
                withSonarQubeEnv('sonarqube-local') {
                    sh '''
                        bash ./mvnw org.sonarsource.scanner.maven:sonar-maven-plugin:sonar \
                          -Dsonar.projectKey=student-management \
                          -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml \
                          -Dsonar.qualitygate.wait=true \
                          -Dsonar.qualitygate.timeout=300
                    '''
                }
            }
        }

        stage('Build and push Docker image') {
            steps {
                sh '''
                    image="$IMAGE_REPOSITORY:$(git rev-parse --short=12 HEAD)"
                    docker build -f dockerfile -t "$image" .
                '''

                withCredentials([usernamePassword(
                    credentialsId: 'docker-hub-cred',
                    usernameVariable: 'DOCKER_USER',
                    passwordVariable: 'DOCKER_TOKEN'
                )]) {
                    sh '''
                        set +x
                        image="$IMAGE_REPOSITORY:$(git rev-parse --short=12 HEAD)"
                        docker_config="$(mktemp -d)"
                        export DOCKER_CONFIG="$docker_config"
                        trap 'rm -rf -- "$docker_config"' EXIT

                        printf '%s' "$DOCKER_TOKEN" |
                            docker login --username "$DOCKER_USER" --password-stdin
                        docker push "$image"
                    '''
                }
            }
        }

        stage('Deploy to Minikube') {
            steps {
                withCredentials([file(
                    credentialsId: 'minikube-deploy-kubeconfig',
                    variable: 'KUBECONFIG'
                )]) {
                    sh '''
                        image="$IMAGE_REPOSITORY:$(git rev-parse --short=12 HEAD)"
                        kubectl -n devops set image deployment/spring-deployment spring-app="$image"
                        kubectl -n devops rollout status deployment/spring-deployment --timeout=2m
                    '''
                }
            }
        }
    }
}