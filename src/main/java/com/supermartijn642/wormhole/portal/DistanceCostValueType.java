package com.supermartijn642.wormhole.portal;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.api.screen.editor.EditorFactory;
import com.supermartijn642.papyrus.api.screen.editor.Editors;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import net.minecraft.locale.Language;

import java.util.ArrayList;
import java.util.List;

/**
 * Stores the constants like any other enum, but shows them with translated names.
 */
public class DistanceCostValueType implements ValueType<DistanceCostType> {

    private static final ValueType<DistanceCostType> ENUM_TYPE = ValueTypes.enumType(DistanceCostType.class);

    private static String getTranslationKey(DistanceCostType value){
        return "config.wormhole.power.distanceCostType." + ENUM_TYPE.toText(value);
    }

    @Override
    public String getId(){
        return "wormhole:distance_cost_type";
    }

    @Override
    public ConfigElement write(DistanceCostType value){
        return ENUM_TYPE.write(value);
    }

    @Override
    public DistanceCostType read(ConfigElement element) throws InvalidValueException{
        return ENUM_TYPE.read(element);
    }

    @Override
    public void encode(DistanceCostType value, PapyrusBuffer buffer){
        ENUM_TYPE.encode(value, buffer);
    }

    @Override
    public DistanceCostType decode(PapyrusBuffer buffer) throws InvalidValueException{
        return ENUM_TYPE.decode(buffer);
    }

    @Override
    public DistanceCostType correct(DistanceCostType value){
        return ENUM_TYPE.correct(value);
    }

    @Override
    public String toText(DistanceCostType value){
        return Language.getInstance().getOrDefault(getTranslationKey(value), ENUM_TYPE.toText(value));
    }

    @Override
    public DistanceCostType parseText(String text) throws InvalidValueException{
        for(DistanceCostType value : DistanceCostType.values()){
            if(this.toText(value).equalsIgnoreCase(text.trim()))
                return value;
        }
        return ENUM_TYPE.parseText(text);
    }

    @Override
    public String getHint(){
        return ENUM_TYPE.getHint();
    }

    @Override
    public EditorFactory<DistanceCostType> getEditor(){
        List<Choice<DistanceCostType>> choices = new ArrayList<>();
        for(DistanceCostType value : DistanceCostType.values())
            choices.add(new Choice<>(value, Message.translatable(getTranslationKey(value), ENUM_TYPE.toText(value))));
        return Editors.cycle(choices);
    }
}
