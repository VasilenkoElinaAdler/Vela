#!/usr/bin/env python3
"""Decision 040 / VE-C-AUDIO-01: exact registered localization parity, not Android fit."""
from pathlib import Path
import audio_inventory as a
ROOT=Path(__file__).resolve().parents[1]
if __name__=='__main__':
    data,pb,_,_,_=a.registered_inputs(ROOT)
    policy=a.strict_json(pb);rows,voice=a.parse_dictionary(data,policy['dictionary_sha256'])
    a.validate_xml(rows,policy,a.actual_xml(ROOT))
    print('Registered exact resource parity PASS:',len(rows),'rows;',len(voice),'planned voice IDs per locale. Runtime acceptance not inferred.')
