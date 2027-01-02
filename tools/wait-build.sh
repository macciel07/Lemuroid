#!/bin/bash
# Waits for the newest APK build and prints its errors. Needs gh.
R=repos/macciel07/lemuroid/actions
id=$(gh api "$R/runs?per_page=1" --jq '.workflow_runs[0].id')
for i in $(seq 1 52); do s=$(gh api $R/runs/$id --jq '.status+" "+(.conclusion//"")'); case "$s" in completed*) break;; esac; sleep 10; done
echo "$id $s"
j=$(gh api $R/runs/$id/jobs --jq '.jobs[0].id')
case "$s" in *failure*) gh api $R/jobs/$j/logs | sed 's/^[^ ]* //' > /tmp/indigo-build.log; grep -n -E '^e: | error: |FAILED|^\* What|^> [^T]|C/C\+\+: .*error' /tmp/indigo-build.log | grep -v Configure | head -50; grep -n -A12 'What went wrong' /tmp/indigo-build.log | head -40;; esac
