#!/bin/sh
# build.sh - make the PBL4 G2 class diagrams.
#
#   sh build.sh
#
# Reads model.txt and layout.txt, writes PBL4_G2_ClassDiagram.asta and one PNG per
# diagram (Class_Overview.png, Class_Geometry.png, Class_AppOutput.png) into this folder.
#
# Needs: macOS, astah professional in /Applications, Java 17 or newer.
# Running it again replaces the .asta file: edit model.txt / layout.txt, not the
# diagrams in astah, or your changes in astah are lost.

cd "$(dirname "$0")" || exit 1

ASTAH="/Applications/astah professional"
JARS="$ASTAH/astah professional.app/Contents/Java"
OUT="PBL4_G2_ClassDiagram.asta"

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

echo "building $OUT ..."
java -cp "$JARS/astah-api.jar:$JARS/astah-pro.jar" BuildClassDiagrams.java \
     model.txt layout.txt "$TMP/$OUT" 2>&1 | grep -v "INFO"

if [ ! -f "$TMP/$OUT" ]; then
    echo "error: no .asta file was made, see the message above" >&2
    exit 1
fi
cp "$TMP/$OUT" .

# --- one PNG per diagram --------------------------------------------------
echo "exporting pictures ..."
sh "$ASTAH/astah-command.sh" -image all -f "$TMP/$OUT" -t png -o "$TMP/png" >/dev/null 2>&1
find "$TMP/png" -name '*.png' -exec cp {} . \;

echo "finished: $OUT"
ls -1 *.png 2>/dev/null | sed 's/^/          /'
