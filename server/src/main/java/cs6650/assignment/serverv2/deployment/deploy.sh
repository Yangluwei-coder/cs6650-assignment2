#!/bin/bash
cd /home/ec2-user/

pkill -f 'chat-server'

nohup /usr/lib/jvm/java-17-amazon-corretto.x86_64/bin/java -jar chat-server-0.0.1-SNAPSHOT.jar > server.log 2>&1 &

echo "Server started on background. Check server.log for details."