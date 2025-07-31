'use client';

export default function SearchButton({ onClick }) {
  return (
    <div className="mt-6">
      <button
        onClick={onClick}
        className="bg-white text-black px-6 py-2 rounded-[20px] hover:bg-gray-200 transition-all min-w-[150px] flex items-center justify-center"
      >
        Search
      </button>
    </div>
  );
}
