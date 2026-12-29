#!/bin/bash
# Puts the files in out/ on a branch of this repository, replacing what was there.
B=$1; D=$(mktemp -d); cp -r out/. $D/; cd $D; git init -q -b $B; git add -A
git -c user.name=build -c user.email=build@users.noreply.github.com commit -qm "Build of $GITHUB_SHA"
git push -q -f "https://x-access-token:$TOKEN@github.com/$GITHUB_REPOSITORY" $B
