'use client';
import Select from '../ClientOnlySelect';

export default function OptionSelect({ value, onChange, options, placeholder }) {
  return (
    <Select
      value={value}
      onChange={onChange}
      options={options}
      placeholder={placeholder}
      isClearable
      className="w-full max-w-xs"
      classNamePrefix="react-select"
      styles={{
        control: (base) => ({
          ...base,
          padding: '6px 12px',
          borderRadius: '20px',
          color: 'white',
          backgroundColor: 'rgba(91, 92, 94, 0.2)',
          border: '1px solid rgb(124, 124, 124)',
          boxShadow: '0 1px 2px rgba(0, 0, 0, 0.23)',
          '&:hover': { borderColor: 'rgb(124, 124, 124)' },
          '&:focus': { borderColor: 'rgb(124, 124, 124)' },
          '&:active': { borderColor: 'rgb(124, 124, 124)' },
          '&:focus-within': { borderColor: 'rgba(0, 0, 0, 0.55)' },
          '&:focus-visible': { borderColor: 'rgb(0, 0, 0)' }
        }),
        placeholder: (base) => ({ ...base, color: 'white' }),
        input: (base) => ({ ...base, color: 'white' }),
        dropdownIndicator: (base) => ({ ...base, color: 'white' }),
        singleValue: (base) => ({ ...base, color: 'white' }),
        menu: (base) => ({
          ...base,
          backgroundColor: 'rgb(0, 0, 0)',
          boxShadow: '0 1px 2px rgba(0, 0, 0, 0.23)'
        }),
        option: (base, state) => ({
          ...base,
          backgroundColor: state.isFocused ? 'rgb(69, 69, 69)' : 'transparent',
          color: 'white',
          '&:active': { backgroundColor: 'rgb(0, 0, 0)' }
        }),
        multiValue: (base) => ({
          ...base,
          backgroundColor: 'rgb(69, 69, 69)',
          borderRadius: '20px'
        }),
        multiValueLabel: (base) => ({ ...base, color: 'white' }),
        multiValueRemove: (base) => ({
          ...base,
          color: 'white',
          '&:hover': { backgroundColor: 'rgb(69, 69, 69)', color: 'red' }
        }),
        indicatorSeparator: (base) => ({ ...base, backgroundColor: 'transparent' })
      }}
    />
  );
}
