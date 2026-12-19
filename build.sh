#!/bin/sh
# build.sh - make the PBL4 G2-1 UML diagrams.
#
#   sh build.sh
#
# 1. BuildClassDiagrams.java reads model.txt and layout.txt and makes the class diagrams.
# 2. BuildOtherDiagrams.java adds the use case, activity, communication and deployment
#    diagrams (usecase.txt, activity.txt, communication.txt, deployment.txt) to the same file.
# Writes PBL4_G2_UMLDiagram.asta and one PNG per diagram into this folder.
#
# Needs: macOS, astah professional in /Applications, Java 17 or newer.
# Running it again replaces the .asta file: edit the .txt files, not the diagrams
# in astah, or your changes in astah are lost.

cd "$(dirname "$0")" || exit 1

ASTAH="/Applications/astah professional"
JARS="$ASTAH/astah professional.app/Contents/Java"
OUT="PBL4_G2_UMLDiagram.asta"

# --- checks -------------------------------------------------------------
if [ ! -f "$JARS/astah-api.jar" ]; then
    echo "error: astah professional was not found in $ASTAH" >&2
    exit 1
fi
if ! command -v java >/dev/null 2>&1; then
    echo "error: java was not found (install Java 17 or newer)" >&2
    exit 1
fi
JAVA_MAJOR=$(java -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -n 1)
if [ -n "$JAVA_MAJOR" ] && [ "$JAVA_MAJOR" -lt 17 ]; then
    echo "error: Java $JAVA_MAJOR is too old, Java 17 or newer is needed" >&2
    exit 1
fi

# --- build the .asta file in a temporary folder ---------------------------
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

CP="$JARS/astah-api.jar:$JARS/astah-pro.jar"

echo "building the class diagrams ..."
java -cp "$CP" BuildClassDiagrams.java model.txt layout.txt "$TMP/$OUT" 2>&1 | grep -v "INFO"
if [ ! -f "$TMP/$OUT" ]; then
    echo "error: no .asta file was made, see the message above" >&2
    exit 1
fi

echo "adding the use case, activity, communication and deployment diagrams ..."
cp "$TMP/$OUT" "$TMP/before.asta"
java -cp "$CP" BuildOtherDiagrams.java usecase.txt activity.txt communication.txt deployment.txt "$TMP/$OUT" 2>&1 | grep -v "INFO"
if cmp -s "$TMP/$OUT" "$TMP/before.asta"; then
    echo "error: the other diagrams were not added, see the message above" >&2
    exit 1
fi
cp "$TMP/$OUT" .

# --- one PNG per diagram --------------------------------------------------
echo "exporting pictures ..."
sh "$ASTAH/astah-command.sh" -image all -f "$TMP/$OUT" -t png -o "$TMP/png" >/dev/null 2>&1
find "$TMP/png" -name '*.png' -exec cp {} . \;

echo "finished: $OUT"
ls -1 *.png 2>/dev/null | sed 's/^/          /'
