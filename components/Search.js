'use client';

import React, { useState } from 'react';
import Select from '../components/ClientOnlySelect'; // Adjust path if needed
import '../styles/selectScrollbar.css'; // Import the CSS file

export default function Search() {
  const carBrands = [...new Set([
    "Acura", "Alfa Romeo", "Audi", "BMW", "Buick", "Cadillac", "Chevrolet",
    "Chrysler", "Citroën", "Dodge", "Ferrari", "Fiat", "Ford", "Genesis",
    "GMC", "Honda", "Hyundai", "Infiniti", "Jaguar", "Jeep", "Kia",
    "Lamborghini", "Land Rover", "Lexus", "Lincoln", "Maserati", "Mazda",
    "McLaren", "Benz", "Mini", "Mitsubishi", "Nissan", "Pagani",
    "Peugeot", "Porsche", "Ram", "Renault", "Rolls-Royce", "Saab", "Subaru",
    "Suzuki", "Tesla", "Toyota", "Volkswagen", "Volvo", "Aston Martin",
    "Bentley", "Bugatti", "Chery", "Daimler", "Daihatsu", "Fisker", "Geely",
    "Great Wall Motors", "Hummer", "Indian", "Isuzu", "Koenigsegg", "Lancia",
    "Lotus", "Plymouth", "Zagato", "Zenvo", "AC", "Austin", "Fuso", "Foton",
    "BYD", "FAW", "SAIC", "Changan", "JAC", "Dongfeng", "Haval", "Xpeng",
    "NIO", "Rivian", "Lucid", "Vauxhall", "Opel", "Dacia", "Citröen",
    "Skoda", "SEAT", "Morgan"
  ])];

  const brandOptions = carBrands.map((brand) => ({
    value: brand,
    label: brand,
  }));

  const brandModelMap = {
    Toyota: ["Corolla", "Camry", "RAV4"],
    Honda: ["Civic", "Accord", "CR-V"],
    BMW: ["X3", "X5", "3 Series"],
    Benz: ["C-Class", "E-Class", "GLC"],
    Ford: ["Focus", "Fiesta", "Explorer"],
    Audi: ["A4", "A6", "Q5"],
    Nissan: ["Altima", "Sentra", "Rogue"],
    Tesla: ["Model S", "Model 3", "Model X"],
    Hyundai: ["Elantra", "Tucson", "Sonata"],
    Kia: ["Sportage", "Sorento", "Forte"],
    // Add more as needed
  };

  const Conditions = [
    "New",
    "Used",
    "Certified Pre-Owned",
    "Damaged",
    "Rebuilt",
    "Salvage",
  ];
  const ConditionOptions = Conditions.map((condition) => ({
    value: condition,
    label: condition,
  }));

  const Countries = [
    "USA",
    "Canada",
    "Mexico",
    "Germany",
    "France",
    "Italy",
    "UK",
    "Japan",
    "China",
    "India",
    "South Korea",
    "Australia",
    "Brazil",
    "Russia",
    "South Africa",
    "Spain",
    "Netherlands",
    "Sweden",
    "Norway",
    "Finland",
    "Denmark",
  ];
  const CountryOptions = Countries.map((country) => ({
    value: country,
    label: country,
  }));

  const [selections, setSelections] = useState({
    Brand: null,
    Model: null,
    Year: null,
    Condition: null,
    Country: null,
  });

  const handleChange = (field) => (selected) => {
    setSelections((prev) => ({
      ...prev,
      [field]: selected,
      ...(field === 'Brand' ? { Model: null } : {}), // Clear Model on Brand change
    }));
  };

  const handleSearch = () => {
    console.log('Search with:', selections);
  };

  const modelOptions = selections.Brand
    ? (brandModelMap[selections.Brand.value] || []).map((model) => ({
        value: model,
        label: model,
      }))
    : [];

  return (
    <div className="w-full flex flex-col items-center rounded-[20px] bg-transparent">
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 w-full max-w-7xl justify-items-center">
        {['Brand', 'Model', 'Condition', 'Country'].map((field) => (
          <Select
            key={field}
            value={selections[field]}
            onChange={handleChange(field)}
            options={
              field === 'Brand'
                ? brandOptions
                : field === 'Model'
                ? modelOptions
                : field === 'Condition'
                ? ConditionOptions
                : field === 'Country'
                ? CountryOptions
                : [] // For Year, add options if needed
            }
            placeholder={`Select a ${field}`}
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
                '&:hover': {
                  borderColor: 'rgb(124, 124, 124)',
                },
                '&:focus': {
                  borderColor: 'rgb(124, 124, 124)',
                },
                '&:active': {
                  borderColor: 'rgb(124, 124, 124)',
                },
                '&:focus-within': {
                  borderColor: 'rgba(0, 0, 0, 0.55)',
                },
                '&:focus-visible': {
                  borderColor: 'rgb(0, 0, 0)',
                },

              }),
              placeholder: (base) => ({
                ...base,
                color: 'white',
              }),
              input: (base) => ({
                ...base,
                color: 'white',
              }),
              dropdownIndicator: (base) => ({
                ...base,
                color: 'white',
              }),
              singleValue: (base) => ({
                ...base,
                color: 'white',
              }),
              menu: (base) => ({
                ...base,
                backgroundColor: 'rgb(0, 0, 0)',
                boxShadow: '0 1px 2px rgba(0, 0, 0, 0.23)',
              }),
              option: (base, state) => ({
                ...base,
                backgroundColor: state.isFocused ? 'rgb(69, 69, 69)' : 'transparent',
                color: 'white',
                '&:active': {
                  backgroundColor: 'rgb(0, 0, 0)',
                },
              }),
              multiValue: (base) => ({
                ...base,
                backgroundColor: 'rgb(69, 69, 69)',
                borderRadius: '20px',
              }),
              multiValueLabel: (base) => ({
                ...base,
                color: 'white',
              }),
              multiValueRemove: (base) => ({
                ...base,
                color: 'white',
                '&:hover': {
                  backgroundColor: 'rgb(69, 69, 69)',
                  color: 'red',
                },
              }),
              indicatorSeparator: (base) => ({
                ...base,
                backgroundColor: 'transparent',
              }),
            }}
          />
        ))}
      </div>

      <div className="mt-6">
        <button
          onClick={handleSearch}
          className="bg-white text-black px-6 py-2 rounded-[20px] hover:bg-gray-200 transition-all min-w-[150px] flex items-center justify-center"
        >
          Search
        </button>
      </div>
    </div>
  );
}
